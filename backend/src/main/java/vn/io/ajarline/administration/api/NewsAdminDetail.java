package vn.io.ajarline.administration.api;

import vn.io.ajarline.media.contract.MediaRef;
import io.swagger.v3.oas.annotations.media.Schema;
import vn.io.ajarline.content.contract.ContentRecordView;
import vn.io.ajarline.content.contract.NewsView;
import vn.io.ajarline.content.contract.PublicationStatus;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * News data of the Admin API.
 */
@Schema(requiredProperties = {
        "id", "type", "title", "slug", "summary", "bodyMarkdown", "media", "source", "coverMediaId", "cover",
        "topicIds", "status", "revision", "publishedAt", "unpublishedAt", "createdAt", "updatedAt"
})
public record NewsAdminDetail(
        UUID id,
        @Schema(allowableValues = "news") String type,
        String title,
        String slug,
        String summary,
        String bodyMarkdown,
        Map<UUID, MediaRef> media,
        NewsSourceEditable source,
        @Schema(nullable = true) UUID coverMediaId,
        @Schema(nullable = true) MediaRef cover,
        List<UUID> topicIds,
        PublicationStatus status,
        long revision,
        Instant publishedAt,
        Instant unpublishedAt,
        Instant createdAt,
        Instant updatedAt
) {
    static NewsAdminDetail from(NewsView view, MediaRef cover, Map<UUID, MediaRef> media) {
        ContentRecordView record = view.record();
        return new NewsAdminDetail(
                record.id(),
                "news",
                record.title(),
                record.slug(),
                record.summary(),
                view.bodyMarkdown(),
                media,
                NewsSourceEditable.from(view.source()),
                record.coverMediaId(),
                cover,
                view.topicIds(),
                record.status(),
                record.revision(),
                record.publishedAt(),
                record.unpublishedAt(),
                record.createdAt(),
                record.updatedAt());
    }
}
