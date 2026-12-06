package vn.io.ajarline.administration.api;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import tools.jackson.databind.json.JsonMapper;
import java.util.List;
import vn.io.ajarline.content.contract.ContentFailureCode;
import vn.io.ajarline.content.contract.ContentImageException;
import vn.io.ajarline.learning.contract.LearningFailureCode;
import vn.io.ajarline.platform.web.ApiProblem;
import vn.io.ajarline.platform.web.ApiProblemWriter;

import static org.assertj.core.api.Assertions.assertThat;

class AdminFailureMappingTest {

    private final ApiProblemWriter problems = new ApiProblemWriter(JsonMapper.builder().build());

    @ParameterizedTest(name = "[{index}] maps {0}")
    @EnumSource(value = ContentFailureCode.class, mode = EnumSource.Mode.EXCLUDE,
            names = {"COVER_MEDIA_NOT_FOUND", "IMAGE_SOURCE_NOT_ALLOWED", "BODY_MEDIA_NOT_FOUND"})
    void response_ShouldNotBeInternalError_WhenContentFailureHasACode(ContentFailureCode code) {
        ResponseEntity<ApiProblem> response = map(code.name());

        assertThat(response.getStatusCode().value()).isNotEqualTo(500);
    }

    @ParameterizedTest(name = "[{index}] maps {0}")
    @EnumSource(value = ContentFailureCode.class, names = {"NEWS_BODY_REQUIRED", "NEWS_SOURCE_REQUIRED"})
    void response_ShouldBeUnprocessable_WhenNewsPartIsMissing(ContentFailureCode code) {
        ResponseEntity<ApiProblem> response = map(code.name());

        assertThat(response.getStatusCode().value()).isEqualTo(422);
    }

    @Test
    void response_ShouldBeConflict_WhenContentWasPublishedOnce() {
        ResponseEntity<ApiProblem> response = map(ContentFailureCode.CONTENT_ALREADY_EVER_PUBLISHED.name());

        assertThat(response.getStatusCode().value()).isEqualTo(409);
    }

    @Test
    void response_ShouldBeInternalError_WhenCodeIsUnknown() {
        ResponseEntity<ApiProblem> response = map("NOT_A_REAL_CODE");

        assertThat(response.getStatusCode().value()).isEqualTo(500);
    }

    @ParameterizedTest(name = "[{index}] maps {0}")
    @EnumSource(LearningFailureCode.class)
    void response_ShouldNotBeInternalError_WhenLearningFailureHasACode(LearningFailureCode code) {
        ResponseEntity<ApiProblem> response = map(code.name());

        assertThat(response.getStatusCode().value()).isNotEqualTo(500);
    }

    @Test
    void response_ShouldBeConflict_WhenContentIsStillInUse() {
        ResponseEntity<ApiProblem> response = map(LearningFailureCode.CONTENT_IN_USE.name());

        assertThat(response.getStatusCode().value()).isEqualTo(409);
    }

    @Test
    void mediaNotFound_ShouldBeAValidationFailureWithTheFieldError_WhenAnImageIsMissing() {
        ResponseEntity<ApiProblem> response = AdminFailureMapping.mediaNotFound(
                problems, new MockHttpServletRequest(), "coverMediaId");

        assertThat(response.getStatusCode().value()).isEqualTo(422);
        assertThat(response.getBody().code()).isEqualTo("VALIDATION_FAILED");
        assertThat(response.getBody().errors()).singleElement().satisfies(error -> {
            assertThat(error.field()).isEqualTo("coverMediaId");
            assertThat(error.code()).isEqualTo("MEDIA_NOT_FOUND");
        });
    }

    @Test
    void imageRejected_ShouldGiveOneEntryForEachSource_WhenSourcesAreNotAllowed() {
        ContentImageException failure = new ContentImageException(
                ContentFailureCode.IMAGE_SOURCE_NOT_ALLOWED, "Not allowed.",
                List.of("https://example.com/a.png", "/b.png"));

        ResponseEntity<ApiProblem> response = AdminFailureMapping.imageRejected(
                problems, new MockHttpServletRequest(), failure, "bodyMarkdown");

        assertThat(response.getStatusCode().value()).isEqualTo(422);
        assertThat(response.getBody().code()).isEqualTo("VALIDATION_FAILED");
        assertThat(response.getBody().errors()).hasSize(2).allSatisfy(error -> {
            assertThat(error.field()).isEqualTo("bodyMarkdown");
            assertThat(error.code()).isEqualTo("IMAGE_SOURCE_NOT_ALLOWED");
        });
        assertThat(response.getBody().errors().get(0).message()).contains("https://example.com/a.png");
    }

    @Test
    void imageRejected_ShouldGiveOneFixedEntry_WhenAnImageWasDeletedDuringTheSave() {
        ContentImageException failure = new ContentImageException(
                ContentFailureCode.BODY_MEDIA_NOT_FOUND, "Deleted.", List.of());

        ResponseEntity<ApiProblem> response = AdminFailureMapping.imageRejected(
                problems, new MockHttpServletRequest(), failure, "overviewMarkdown");

        assertThat(response.getBody().errors()).singleElement().satisfies(error -> {
            assertThat(error.field()).isEqualTo("overviewMarkdown");
            assertThat(error.code()).isEqualTo("MEDIA_NOT_FOUND");
        });
    }

    private ResponseEntity<ApiProblem> map(String code) {
        return AdminFailureMapping.response(problems, new MockHttpServletRequest(), code);
    }
}
