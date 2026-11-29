package vn.io.ajarline.content.application;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.content.contract.ProjectionSource;
import vn.io.ajarline.content.contract.ProjectionSourceReader;
import vn.io.ajarline.content.contract.TopicAssignmentPort;
import vn.io.ajarline.content.contract.TopicLabel;
import vn.io.ajarline.content.infrastructure.persistence.ArticleEntity;
import vn.io.ajarline.content.infrastructure.persistence.ArticleJpaRepository;
import vn.io.ajarline.content.infrastructure.persistence.ContentItemEntity;
import vn.io.ajarline.content.infrastructure.persistence.ContentItemJpaRepository;
import vn.io.ajarline.content.infrastructure.persistence.NewsEntity;
import vn.io.ajarline.content.infrastructure.persistence.NewsJpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Reads projection data from the tables that content owns.
 */
@Component
public class ProjectionSourceAdapter implements ProjectionSourceReader {

    private final ContentItemJpaRepository contentRepository;
    private final ArticleJpaRepository articleRepository;
    private final NewsJpaRepository newsRepository;
    private final TopicAssignmentPort topicAssignment;

    public ProjectionSourceAdapter(ContentItemJpaRepository contentRepository,
                                   ArticleJpaRepository articleRepository,
                                   NewsJpaRepository newsRepository,
                                   TopicAssignmentPort topicAssignment) {
        this.contentRepository = contentRepository;
        this.articleRepository = articleRepository;
        this.newsRepository = newsRepository;
        this.topicAssignment = topicAssignment;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public OptionalLong revisionOf(UUID contentId) {
        return toOptionalLong(contentRepository.findRevisionById(contentId));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public OptionalLong lockRevisionOf(UUID contentId) {
        return toOptionalLong(contentRepository.findRevisionByIdForNoKeyUpdate(contentId));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<ProjectionSource> sourceOf(UUID contentId) {
        return contentRepository.findById(contentId).map(this::toSource);
    }

    private ProjectionSource toSource(ContentItemEntity item) {
        UUID id = item.getId();
        return switch (item.getType()) {
            case ARTICLE -> {
                ArticleEntity article = articleRepository.findById(id).orElseThrow(
                        () -> new IllegalStateException("Article subtype row is missing for " + id));
                yield source(item, article.getBodyMarkdown(), null, null);
            }
            case NEWS -> {
                NewsEntity news = newsRepository.findById(id).orElseThrow(
                        () -> new IllegalStateException("News subtype row is missing for " + id));
                yield source(item, news.getBodyMarkdown(),
                        news.getSourceName(), news.getSourcePublishedAt());
            }
            // The text of a Series or Module belongs to learning.
            case SERIES, MODULE -> source(item, null, null, null);
        };
    }

    private ProjectionSource source(ContentItemEntity item, String bodyMarkdown,
                                    String sourceName, Instant sourcePublishedAt) {
        List<String> topicNames = topicAssignment.topicLabelsOf(item.getId()).stream()
                .map(TopicLabel::name)
                .toList();
        return new ProjectionSource(
                item.getId(),
                item.getType(),
                item.getTitle(),
                item.getSummary(),
                topicNames,
                bodyMarkdown,
                sourceName,
                sourcePublishedAt,
                item.getPublishedAt());
    }

    private static OptionalLong toOptionalLong(Optional<Long> value) {
        return value.map(OptionalLong::of).orElseGet(OptionalLong::empty);
    }
}
