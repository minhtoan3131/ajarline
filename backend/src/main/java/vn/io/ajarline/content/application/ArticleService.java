package vn.io.ajarline.content.application;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.content.contract.*;
import vn.io.ajarline.content.infrastructure.persistence.ArticleEntity;
import vn.io.ajarline.content.infrastructure.persistence.ArticleJpaRepository;
import vn.io.ajarline.content.infrastructure.persistence.ContentItemEntity;
import vn.io.ajarline.content.infrastructure.persistence.ContentItemJpaRepository;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class ArticleService
        implements ArticleCreator, ArticleReader, ArticleEditor, ArticleRemover {
    private static final String SLUG_CONSTRAINT = "uk_content_item_type_slug";
    private final ContentItemJpaRepository contentRepository;
    private final ArticleJpaRepository articleRepository;
    private final ArticlePolicy policy;
    private final Clock clock;
    private final TopicAssignmentPort topicAssignment;
    private final ArticlePlacementPort placementPort;
    private final LearningContextPort learningContext;
    private final PublicLearningContextPort publicLearning;
    private final ContentRevisionCommands revisions;
    private final ContentRecordWriter recordWriter;
    private final ProjectionRequestPort projections;
    private final ContentImages contentImages;
    private final ContentRecordReader recordReader;

    public ArticleService(ContentItemJpaRepository contentRepository,
                          ArticleJpaRepository articleRepository, ArticlePolicy policy, Clock clock,
                          TopicAssignmentPort topicAssignment, ArticlePlacementPort placementPort,
                          LearningContextPort learningContext, PublicLearningContextPort publicLearning,
                          ContentRevisionCommands revisions, ContentRecordWriter recordWriter,
                          ProjectionRequestPort projections, ContentImages contentImages,
                          ContentRecordReader recordReader) {
        this.contentRepository = contentRepository;
        this.articleRepository = articleRepository;
        this.policy = policy;
        this.clock = clock;
        this.topicAssignment = topicAssignment;
        this.placementPort = placementPort;
        this.learningContext = learningContext;
        this.publicLearning = publicLearning;
        this.revisions = revisions;
        this.recordWriter = recordWriter;
        this.projections = projections;
        this.contentImages = contentImages;
        this.recordReader = recordReader;
    }

    @Override
    @Transactional
    public ArticleView create(ArticleContentInput input) {
        ArticleContentInput normalizedInput = policy.normalizeAndValidate(input);
        // The images are checked before the first write, so a bad image leaves nothing behind.
        BodyImages images = contentImages.requireUsable(normalizedInput.bodyMarkdown());
        UUID id = UUID.randomUUID();
        Instant now = clock.instant();
        ArticlePlacement placement = normalizedInput.placement();

        // The parent is locked before anything is written, like in every other writer.
        placementPort.lockStructure(id, moduleIdOf(placement));

        ContentItemEntity contentItemEntity = ContentItemEntity.draftArticle(id, normalizedInput.slug(),
                normalizedInput.title(), normalizedInput.summary(), now);
        ArticleEntity articleEntity = new ArticleEntity(id, normalizedInput.bodyMarkdown());

        contentRepository.save(contentItemEntity);
        articleRepository.save(articleEntity);
        flushCanonicalWrite();
        // The common row and the Article row are written. The places of use point at them.
        contentImages.replaceUsages(id, images);
        // The Article row must exist before a membership or an assignment can point at it.
        // A new Article is in no Module yet, so a standalone one has nothing to place.
        PlacementChange change = placement == null
                ? PlacementChange.UNCHANGED
                : placementPort.place(id, placement);
        topicAssignment.replaceAssignments(id, normalizedInput.topicIds());
        requestProjection(contentItemEntity);
        // Last, because this statement clears the persistence context. The new Article is not
        // in the set: it starts at revision 1.
        revisions.advanceRevisions(change.revisionTargets(), now);
        return toView(contentItemEntity, articleEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public ArticleView get(UUID id) {
        ContentItemEntity contentItemEntity = contentRepository.findById(id)
                .filter(contentItem -> contentItem.getType() == ContentType.ARTICLE)
                .orElseThrow(() -> notFound(id));
        ArticleEntity articleEntity = requireArticle(id);
        return toView(contentItemEntity, articleEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PublicArticleView> findPublishedBySlug(String slug) {
        if (slug == null) {
            return Optional.empty();
        }
        return contentRepository.findByTypeAndSlugAndStatus(
                        ContentType.ARTICLE,
                        slug,
                        PublicationStatus.PUBLISHED)
                .map(content -> new PublicArticleView(
                        toView(content, requireArticle(content.getId())),
                        recordReader.mediaOf(content.getId()),
                        topicAssignment.topicLabelsOf(content.getId()),
                        publicLearning.articleContextOf(content.getId())));
    }

    private ArticleEntity requireArticle(UUID uuid) {
        return articleRepository.findById(uuid).orElseThrow(
                () -> new IllegalArgumentException("Article subtype row is missing for " + uuid)
        );
    }

    /**
     * Flushes Article changes to detect database errors before commit.
     * Converts slug conflicts into content errors.
     */
    private void flushCanonicalWrite() {
        try {
            contentRepository.flush();
            articleRepository.flush();
        } catch (DataIntegrityViolationException exception) {
            if (containsConstraint(exception, SLUG_CONSTRAINT)) {
                throw new ContentOperationException(
                        ContentFailureCode.SLUG_CONFLICT,
                        "An Article with this slug already exists.",
                        exception
                );
            }
            throw exception;
        }
    }

    private void requestProjection(ContentItemEntity item) {
        projections.request(List.of(new ProjectionTarget(item.getId(), item.getRevision())));
    }

    private boolean containsConstraint(Throwable failure, String constraint) {
        Throwable current = failure;
        while (current != null) {
            if (current.getMessage() != null
                    && current.getMessage().contains(constraint)
            ) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private ArticleView toView(ContentItemEntity content, ArticleEntity article) {
        return new ArticleView(
                content.getId(),
                content.getType(),
                content.getTitle(),
                content.getSlug(),
                content.getSummary(),
                article.getBodyMarkdown(),
                content.getStatus(),
                content.getRevision(),
                content.getPublishedAt(),
                content.getUnpublishedAt(),
                content.getCreatedAt(),
                content.getUpdatedAt(),
                topicAssignment.topicIdsOf(content.getId()),
                learningContext.placementOf(content.getId()).orElse(null)
        );
    }

    private UUID moduleIdOf(ArticlePlacement placement) {
        return placement == null ? null : placement.moduleId();
    }

    private ContentOperationException notFound(UUID id) {
        return new ContentOperationException(ContentFailureCode.CONTENT_NOT_FOUND,
                "Article was not found: " + id);
    }

    @Override
    @Transactional
    public ArticleView replace(UUID id, long expectedRevision, ArticleContentInput input) {
        ArticleContentInput normalizedInput = policy.normalizeAndValidate(input);
        ArticlePlacement placement = normalizedInput.placement();

        // Ask the Article table, not the common record. A copy of the common record in the
        // persistence context would hide the fresh row from the locking read below.
        if (!articleRepository.existsById(id)) {
            throw notFound(id);
        }
        // Parent before child: lock the Modules first, then the Article.
        placementPort.lockStructure(id, moduleIdOf(placement));
        LockedArticle locked = lockArticle(id, expectedRevision);
        ContentItemEntity contentItemEntity = locked.content();
        ArticleEntity articleEntity = locked.article();

        if (contentItemEntity.getRevision() != expectedRevision) {
            throw new ContentOperationException(
                    ContentFailureCode.REVISION_CONFLICT,
                    "Article revision does not match the expected revision."
            );
        }

        boolean hasSlugChanged = !contentItemEntity.getSlug().equals(normalizedInput.slug());
        if (contentItemEntity.hasEverBeenPublished() && hasSlugChanged) {
            throw new ContentOperationException(
                    ContentFailureCode.SLUG_IMMUTABLE_AFTER_PUBLICATION,
                    "Slug cannot change after the first publication."
            );
        }

        if (contentItemEntity.getStatus() == PublicationStatus.PUBLISHED) {
            policy.requirePublishable(normalizedInput.summary(), normalizedInput.bodyMarkdown());
        }

        // The images are checked before the first write. A text that did not change keeps its images.
        boolean hasBodyChanged = !articleEntity.hasSameBody(normalizedInput.bodyMarkdown());
        BodyImages images = null;
        if (hasBodyChanged) {
            images = contentImages.requireUsable(normalizedInput.bodyMarkdown());
            if (contentItemEntity.getStatus() == PublicationStatus.PUBLISHED) {
                contentImages.requireDescribed(normalizedInput.bodyMarkdown());
            }
        }

        // The place and the Topics are written here, before any decision to return early, so
        // that one failure rolls back the whole save.
        PlacementChange change = placementPort.place(id, placement);
        boolean hasCommonChanged = !contentItemEntity.hasSameEditableContent(
                normalizedInput.title(),
                normalizedInput.slug(),
                normalizedInput.summary(),
                contentItemEntity.getCoverMediaId()
        );
        boolean hasTopicsChanged = topicAssignment.replaceAssignments(id, normalizedInput.topicIds());
        if (!hasCommonChanged && !hasBodyChanged && !hasTopicsChanged && !change.changed()) {
            return toView(contentItemEntity, articleEntity);
        }

        Instant now = clock.instant();
        // This also raises the revision when only the place changed.
        contentItemEntity.replaceEditTableContent(
                normalizedInput.title(),
                normalizedInput.slug(),
                normalizedInput.summary(),
                contentItemEntity.getCoverMediaId(),
                now
        );

        articleEntity.replaceBody(normalizedInput.bodyMarkdown());
        flushCanonicalWrite();
        if (hasBodyChanged) {
            contentImages.replaceUsages(id, images);
        }
        requestProjection(contentItemEntity);
        // Last, because this statement clears the persistence context. The Article is not in
        // the set: it rose above.
        revisions.advanceRevisions(change.revisionTargets(), now);
        return toView(contentItemEntity, articleEntity);
    }


    @Override
    @Transactional
    public void delete(UUID id, long expectedRevision) {
        // Ask the Article table, not the common record. A copy of the common record in the
        // persistence context would hide the fresh row from the locking read below.
        if (!articleRepository.existsById(id)) {
            throw notFound(id);
        }
        // Parent before child: lock the Module the Article is in, then the Article.
        placementPort.lockStructure(id, null);
        DeletableRecord record = recordWriter.lockForDelete(id, ContentType.ARTICLE, expectedRevision);

        PlacementChange change = placementPort.place(id, null);
        recordWriter.deleteRecord(record);
        // Last, because this statement clears the persistence context. The deleted Article
        // is not in the set.
        revisions.advanceRevisions(change.revisionTargets(), clock.instant());
    }

    private LockedArticle lockArticle(UUID id, long expectedRevision) {
        ContentItemEntity content = contentRepository.findByIdForUpdate(id)
                .filter(item -> item.getType() == ContentType.ARTICLE)
                .orElseThrow(() -> notFound(id));
        ArticleEntity article = requireArticle(id);
        requireExpectedRevision(content, expectedRevision);
        return new LockedArticle(content, article);
    }

    private void requireExpectedRevision(
            ContentItemEntity content,
            long expectedRevision
    ) {
        if (content.getRevision() != expectedRevision) {
            throw new ContentOperationException(
                    ContentFailureCode.REVISION_CONFLICT,
                    "Article revision does not match the expected revision.");
        }
    }
    private record LockedArticle(ContentItemEntity content, ArticleEntity article) {}
}
