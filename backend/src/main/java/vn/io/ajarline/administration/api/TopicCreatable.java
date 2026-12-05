package vn.io.ajarline.administration.api;

import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.JsonNode;
import vn.io.ajarline.topic.contract.TopicCreateInput;

import java.util.Set;
import java.util.UUID;

/**
 * Represents the complete payload for creating a Topic at the Admin HTTP boundary.
 */
@Schema(
        description = "Complete payload for creating a Topic. The slug cannot be changed later.",
        requiredProperties = {"slug", "name", "description", "active", "pictureMediaId"}
)
public record TopicCreatable(
        String slug,
        String name,
        String description,
        boolean active,
        @Schema(nullable = true) UUID pictureMediaId
) {

    private static final Set<String> FIELD_NAMES = Set.of("slug", "name", "description", "active", "pictureMediaId");

    static TopicCreatable parse(JsonNode body) {
        TopicPayloadFields.requireExactFields(body, FIELD_NAMES);
        return new TopicCreatable(
                TopicPayloadFields.requiredText(body.get("slug"), "slug"),
                TopicPayloadFields.requiredText(body.get("name"), "name"),
                TopicPayloadFields.nullableText(body.get("description"), "description"),
                TopicPayloadFields.requiredBoolean(body.get("active"), "active"),
                LearningPayloadFields.nullableUuid(body.get("pictureMediaId"), "pictureMediaId"));
    }

    TopicCreateInput toInput() {
        return new TopicCreateInput(slug, name, description, active, pictureMediaId);
    }
}
