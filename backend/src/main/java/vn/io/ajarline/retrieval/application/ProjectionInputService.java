package vn.io.ajarline.retrieval.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.content.contract.ProjectionSource;
import vn.io.ajarline.content.contract.ProjectionSourceReader;
import vn.io.ajarline.learning.contract.LearningOverviewReader;

import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Reads the revision and the own text of one content item.
 */
@Service
public class ProjectionInputService {

    private final ProjectionSourceReader sources;
    private final LearningOverviewReader overviews;

    public ProjectionInputService(ProjectionSourceReader sources,
                                  LearningOverviewReader overviews) {
        this.sources = sources;
        this.overviews = overviews;
    }

    /**
     * Returns empty when the item does not exist.
     */
    @Transactional(readOnly = true)
    public Optional<ProjectionInput> read(UUID contentId) {
        // The revision must be read before the text. When another writer commits between
        // the two reads, the text is newer than this revision, and the check at activation
        // rejects it. The other order could save old text under a new revision.
        OptionalLong revision = sources.revisionOf(contentId);
        if (revision.isEmpty()) {
            return Optional.empty();
        }
        return sources.sourceOf(contentId)
                .map(source -> new ProjectionInput(
                        revision.getAsLong(), source, ownMarkdownOf(source)));
    }

    private String ownMarkdownOf(ProjectionSource source) {
        return switch (source.type()) {
            case ARTICLE, NEWS -> source.bodyMarkdown();
            case SERIES -> overviews.seriesOverviewOf(source.contentId());
            case MODULE -> overviews.moduleOverviewOf(source.contentId());
        };
    }
}
