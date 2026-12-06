package vn.io.ajarline.administration.api;

import io.swagger.v3.oas.annotations.media.Schema;
import vn.io.ajarline.content.contract.ArticleView;
import vn.io.ajarline.content.contract.PublicationStatus;
import vn.io.ajarline.media.contract.MediaRef;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Represents the Article data returned by the Admin API.
 */
@Schema(requiredProperties = {
        "id", "type", "title", "slug", "summary", "bodyMarkdown", "media",
        "moduleId", "position", "topicIds", "status", "revision",
        "publishedAt", "unpublishedAt", "createdAt", "updatedAt"
})
public record ArticleAdminDetail(
        UUID id,
        String type,
        String title,
        String slug,
        String summary,
        String bodyMarkdown,
        Map<UUID, MediaRef> media,
        UUID moduleId,
        Integer position,
        List<UUID> topicIds,
        PublicationStatus status,
        long revision,
        Instant publishedAt,
        Instant unpublishedAt,
        Instant createdAt,
        Instant updatedAt
) {
    static ArticleAdminDetail from(ArticleView view, Map<UUID, MediaRef> media) {
        return new ArticleAdminDetail(
                view.id(),
                "article",
                view.title(),
                view.slug(),
                view.summary(),
                view.bodyMarkdown(),
                media,
                view.placement() == null ? null : view.placement().moduleId(),
                view.placement() == null ? null : view.placement().position(),
                view.topicIds(),
                view.status(),
                view.revision(),
                view.publishedAt(),
                view.unpublishedAt(),
                view.createdAt(),
                view.updatedAt()
        );
    }
}
