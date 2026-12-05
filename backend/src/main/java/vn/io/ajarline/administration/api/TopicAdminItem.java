package vn.io.ajarline.administration.api;

import io.swagger.v3.oas.annotations.media.Schema;
import vn.io.ajarline.topic.contract.TopicView;
import vn.io.ajarline.media.contract.MediaRef;

import java.time.Instant;
import java.util.UUID;

/**
 * Represents one Topic returned by the Admin API, including inactive Topics.
 */
@Schema(requiredProperties = {
        "id", "slug", "name", "description", "active", "pictureMediaId", "picture", "createdAt", "updatedAt"
})
public record TopicAdminItem(
        UUID id,
        String slug,
        String name,
        String description,
        boolean active,
        @Schema(nullable = true) UUID pictureMediaId,
        @Schema(nullable = true) MediaRef picture,
        Instant createdAt,
        Instant updatedAt
) {
    static TopicAdminItem from(TopicView view, MediaRef picture) {
        return new TopicAdminItem(
                view.id(),
                view.slug(),
                view.name(),
                view.description(),
                view.active(),
                view.pictureMediaId(),
                picture,
                view.createdAt(),
                view.updatedAt());
    }
}
