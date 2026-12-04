package vn.io.ajarline.administration.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Set;
import tools.jackson.databind.JsonNode;
import vn.io.ajarline.media.contract.MediaMetadataInput;

/**
 * Represents the metadata part of an upload at the Admin HTTP boundary.
 * It reads the shape only. The values are checked by the media capability.
 */
@Schema(
        description = "Information about the image. Every key must be present; a value can be null.",
        requiredProperties = {"license", "credit", "sourceUrl", "altDefault", "note"}
)
public record MediaMetadataEditable(
        String license,
        String credit,
        String sourceUrl,
        String altDefault,
        String note
) {

    private static final Set<String> FIELD_NAMES = Set.of("license", "credit", "sourceUrl", "altDefault", "note");

    static MediaMetadataEditable parse(JsonNode body) {
        if (body == null || !body.isObject()) {
            throw AdminApiException.invalidRequest("The metadata part must be a JSON object.");
        }
        if (!Set.copyOf(body.propertyNames()).equals(FIELD_NAMES)) {
            throw AdminApiException.invalidRequest(
                    "The metadata part must contain exactly these fields: "
                            + String.join(", ", FIELD_NAMES.stream().sorted().toList()) + ".");
        }
        return new MediaMetadataEditable(
                text(body, "license"),
                text(body, "credit"),
                text(body, "sourceUrl"),
                text(body, "altDefault"),
                text(body, "note"));
    }

    MediaMetadataInput toInput() {
        return new MediaMetadataInput(license, credit, sourceUrl, altDefault, note);
    }

    private static String text(JsonNode body, String field) {
        JsonNode value = body.get(field);
        if (value.isNull()) {
            return null;
        }
        if (!value.isString()) {
            throw AdminApiException.invalidRequest(field + " must be a JSON string or null.");
        }
        return value.asString();
    }
}
