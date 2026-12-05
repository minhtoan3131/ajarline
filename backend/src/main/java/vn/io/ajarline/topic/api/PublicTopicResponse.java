package vn.io.ajarline.topic.api;

import vn.io.ajarline.media.contract.MediaRef;

import io.swagger.v3.oas.annotations.media.Schema;
import vn.io.ajarline.topic.application.PublicTopicView;

import java.util.UUID;

/**
 * Represents one public Topic. The active flag is never part of it.
 */
@Schema(requiredProperties = {"id", "slug", "name", "description", "picture"})
public record PublicTopicResponse(
        UUID id,
        String slug,
        String name,
        @Schema(nullable = true) String description,
        @Schema(nullable = true) MediaRef picture
) {
    static PublicTopicResponse from(PublicTopicView view) {
        return new PublicTopicResponse(view.id(), view.slug(), view.name(), view.description(), view.picture());
    }
}
