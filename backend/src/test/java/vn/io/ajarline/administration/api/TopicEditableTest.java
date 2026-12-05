package vn.io.ajarline.administration.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class TopicEditableTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String ID = "7c9e6679-7425-40de-944b-e07fc1f90ae7";

    @Test
    void parse_ShouldReadTheUuid_WhenPictureIsAUuid() {
        TopicEditable editable = TopicEditable.parse(json(body("\"" + ID + "\"")));

        assertThat(editable.pictureMediaId()).hasToString(ID);
    }

    @Test
    void parse_ShouldReadNull_WhenPictureIsNull() {
        assertThat(TopicEditable.parse(json(body("null"))).pictureMediaId()).isNull();
    }

    @Test
    void parse_ShouldRejectBody_WhenPictureKeyIsMissing() {
        String missing = "{\"name\": \"Java\", \"description\": null, \"active\": true}";

        assertThatThrownBy(() -> TopicEditable.parse(json(missing)))
                .isInstanceOfSatisfying(AdminApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("INVALID_REQUEST"));
    }

    @Test
    void parse_ShouldRejectBodyAsInvalidUuid_WhenPictureIsNotAUuid() {
        assertThatThrownBy(() -> TopicEditable.parse(json(body("\"not-a-uuid\""))))
                .isInstanceOfSatisfying(AdminApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("INVALID_UUID"));
    }

    @Test
    void parse_ShouldRejectBodyAsInvalidUuid_WhenPictureIsANumber() {
        assertThatThrownBy(() -> TopicEditable.parse(json(body("42"))))
                .isInstanceOfSatisfying(AdminApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("INVALID_UUID"));
    }

    private static String body(String picture) {
        return "{\"name\": \"Java\", \"description\": null, \"active\": true, \"pictureMediaId\": "
                + picture + "}";
    }

    private static JsonNode json(String text) {
        return JSON.readTree(text);
    }
}
