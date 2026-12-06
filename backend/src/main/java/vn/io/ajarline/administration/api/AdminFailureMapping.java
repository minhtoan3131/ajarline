package vn.io.ajarline.administration.api;

import vn.io.ajarline.content.contract.ContentFailureCode;
import vn.io.ajarline.content.contract.ContentImageException;
import vn.io.ajarline.platform.web.ApiFieldError;
import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import vn.io.ajarline.platform.web.ApiProblem;
import vn.io.ajarline.platform.web.ApiProblemWriter;

import java.util.Map;

import static java.util.Map.entry;

final class AdminFailureMapping {
    private static final Map<String, Problem> PROBLEMS = Map.ofEntries(
            entry("CONTENT_NOT_FOUND", new Problem(404, "Content was not found", "Content was not found.")),
            entry("VALIDATION_FAILED", new Problem(422, "Request validation failed", "One or more fields are invalid.")),
            entry("SLUG_CONFLICT", new Problem(409, "Slug conflicts", "Content with this slug already exists.")),
            entry("SLUG_IMMUTABLE_AFTER_PUBLICATION", new Problem(409, "Slug cannot be changed", "The slug cannot change after first publication.")),
            entry("REVISION_CONFLICT", new Problem(412, "Revision conflict", "The resource changed since it was loaded.")),
            entry("TOPIC_REFERENCE_NOT_FOUND", new Problem(422, "Topic reference was not found", "One or more Topic ids do not exist.")),
            entry("INACTIVE_TOPIC_ASSIGNMENT", new Problem(422, "Topic cannot be assigned", "An inactive Topic cannot be newly assigned.")),
            entry("CONTENT_SUMMARY_REQUIRED", new Problem(422, "Summary is required", "Published content must have a summary.")),
            entry("ARTICLE_BODY_REQUIRED", new Problem(422, "Body is required", "A published Article must have a body.")),
            entry("NEWS_BODY_REQUIRED", new Problem(422, "Body is required", "A published News item must have a body.")),
            entry("NEWS_SOURCE_REQUIRED", new Problem(422, "Source is required", "A published News item must have a source name and a valid source URL.")),
            entry("SERIES_OVERVIEW_REQUIRED", new Problem(422, "Overview is required", "A published Series must have an overview.")),
            entry("MODULE_OVERVIEW_REQUIRED", new Problem(422, "Overview is required", "A published Module must have an overview.")),
            entry("SERIES_REFERENCE_NOT_FOUND", new Problem(422, "Series reference was not found", "The Series does not exist.")),
            entry("MODULE_REFERENCE_NOT_FOUND", new Problem(422, "Module reference was not found", "The Module does not exist.")),
            entry("INVALID_POSITION", new Problem(422, "Position is invalid", "The position is outside the allowed range.")),
            entry("ORDER_SET_CONFLICT", new Problem(409, "Order does not match the children", "The ids must be exactly the current children.")),
            entry("INVALID_PUBLICATION_STATE", new Problem(409, "Content cannot be unpublished from the current state", "Content cannot be unpublished from the current state.")),
            entry("MODULE_HAS_NO_PUBLIC_ARTICLE", new Problem(422, "Module has no public Article", "A Module needs at least one published Article before it can be published.")),
            entry("SERIES_HAS_NO_PUBLIC_MODULE", new Problem(422, "Series has no public Module", "A Series needs at least one published Module with a published Article before it can be published.")),
            entry("CONTENT_ALREADY_EVER_PUBLISHED", new Problem(409, "Content cannot be hard-deleted in its current state", "Content cannot be hard-deleted in its current state.")),
            entry("CONTENT_IN_USE", new Problem(409, "Content cannot be hard-deleted in its current state", "Content cannot be hard-deleted in its current state.")),
            entry("CONTENT_IMAGE_ALT_REQUIRED", new Problem(422, "Image alt text is required", "Every image needs an alt text before the content can be public."))
    );

    private AdminFailureMapping() {
    }

    static ResponseEntity<ApiProblem> response(ApiProblemWriter problems, HttpServletRequest request, String code) {
        Problem problem = PROBLEMS.get(code);
        if (problem == null) {
            return problems.response(request, 500, "INTERNAL_ERROR", "Unexpected internal failure", "Unexpected internal failure.");
        }
        return problems.response(request, problem.status(), code, problem.title(), problem.detail());
    }

    private record Problem(int status, String title, String detail) {
    }
    /**
     * Builds the failure for an image id that is not in the library. The field name belongs to
     * HTTP, so the caller gives it.
     */
    static ResponseEntity<ApiProblem> mediaNotFound(
            ApiProblemWriter problems, HttpServletRequest request, String field) {
        return problems.response(
                request, 422, "VALIDATION_FAILED", "Request validation failed",
                "One or more fields are invalid.",
                List.of(new ApiFieldError(field, "MEDIA_NOT_FOUND", "The image is not in the library.")));
    }

    /**
     * Builds the failure for images that a Markdown text cannot use. Each rejected image is one
     * entry. An empty list means an image was deleted during the save, so the entry has a fixed
     * message. The field name belongs to HTTP, so the caller gives it.
     */
    static ResponseEntity<ApiProblem> imageRejected(
            ApiProblemWriter problems, HttpServletRequest request,
            ContentImageException failure, String field) {
        boolean missing = failure.code() == ContentFailureCode.BODY_MEDIA_NOT_FOUND;
        String code = missing ? "MEDIA_NOT_FOUND" : "IMAGE_SOURCE_NOT_ALLOWED";
        String prefix = missing
                ? "The image is not in the library: "
                : "This image source is not allowed: ";
        List<ApiFieldError> errors = failure.rejected().isEmpty()
                ? List.of(new ApiFieldError(field, code, "The image is not in the library."))
                : failure.rejected().stream()
                        .map(rejected -> new ApiFieldError(field, code, prefix + rejected))
                        .toList();
        return problems.response(
                request, 422, "VALIDATION_FAILED", "Request validation failed",
                "One or more fields are invalid.", errors);
    }
}
