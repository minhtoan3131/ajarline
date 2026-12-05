package vn.io.ajarline.administration.api;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaOperationException;
import vn.io.ajarline.platform.web.ApiFieldError;
import vn.io.ajarline.platform.web.ApiProblem;
import vn.io.ajarline.platform.web.ApiProblemWriter;
import vn.io.ajarline.platform.web.ApiQueryException;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = AdminMediaController.class)
public class AdminMediaExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(AdminMediaExceptionHandler.class);

    private final ApiProblemWriter problems;

    public AdminMediaExceptionHandler(ApiProblemWriter problems) {
        this.problems = problems;
    }

    @ExceptionHandler(AdminApiException.class)
    ResponseEntity<ApiProblem> boundary(AdminApiException exception, HttpServletRequest request) {
        return problems.response(
                request, exception.status(), exception.code(), exception.title(), exception.getMessage());
    }

    @ExceptionHandler(ApiQueryException.class)
    ResponseEntity<ApiProblem> invalidQuery(ApiQueryException exception, HttpServletRequest request) {
        return problems.response(
                request, 400, exception.code(), exception.title(), exception.getMessage());
    }

    @ExceptionHandler(MediaOperationException.class)
    ResponseEntity<ApiProblem> media(MediaOperationException exception, HttpServletRequest request) {
        MediaFailureCode code = exception.code();
        if (code == MediaFailureCode.STORAGE_FAILURE || code == MediaFailureCode.IMAGE_PROCESSING_FAILED) {
            LOG.error("Media operation failed: {}", code, exception);
            return internalError(request);
        }
        ProblemMapping mapping = mapping(code);
        List<ApiFieldError> errors = exception.errors().isEmpty()
                ? null
                : exception.errors().stream()
                .map(error -> new ApiFieldError(error.field(), error.code(), error.message()))
                .toList();
        return problems.response(request, mapping.status, code.name(), mapping.title, mapping.detail, errors);
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    ResponseEntity<ApiProblem> missingPart(HttpServletRequest request) {
        return problems.response(
                request, 400, "INVALID_REQUEST", "Request is invalid",
                "The request must have a file part and a metadata part.");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiProblem> malformedJson(HttpServletRequest request) {
        return problems.response(
                request, 400, "MALFORMED_JSON",
                "Request JSON is malformed", "Request JSON is malformed.");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiProblem> invalidUuid(HttpServletRequest request) {
        return problems.response(
                request, 400, "INVALID_UUID",
                "UUID is invalid", "id must be a valid UUID.");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ApiProblem> unsupportedMediaType(HttpServletRequest request) {
        return problems.response(
                request, 415, "UNSUPPORTED_MEDIA_TYPE",
                "Unsupported media type",
                "Use multipart/form-data for an upload and application/json for an update.");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiProblem> unexpected(Exception exception, HttpServletRequest request) {
        LOG.error("Unexpected failure in a media operation", exception);
        return internalError(request);
    }

    private ResponseEntity<ApiProblem> internalError(HttpServletRequest request) {
        return problems.response(
                request, 500, "INTERNAL_ERROR",
                "Unexpected internal failure", "Unexpected internal failure.");
    }

    private record ProblemMapping(int status, String title, String detail) {
    }

    private ProblemMapping mapping(MediaFailureCode code) {
        return switch (code) {
            case VALIDATION_FAILED -> new ProblemMapping(422, "Request validation failed",
                    "One or more fields are invalid.");
            case UNSUPPORTED_IMAGE_TYPE -> new ProblemMapping(422, "Image type is not supported",
                    "Only JPEG, PNG, WebP and SVG images are accepted.");
            case IMAGE_UNREADABLE -> new ProblemMapping(422, "Image cannot be read",
                    "The file is damaged or is not a valid image.");
            case IMAGE_TOO_LARGE_DIMENSIONS -> new ProblemMapping(422, "Image is too large",
                    "The image must be at most 40 megapixels and 12000 pixels on each side.");
            case SVG_NOT_ALLOWED -> new ProblemMapping(422, "SVG has parts that are not allowed",
                    "The SVG file has elements or attributes that are not allowed.");
            case MEDIA_NOT_FOUND -> new ProblemMapping(404, "Image was not found",
                    "Image was not found.");
            case MEDIA_IN_USE -> new ProblemMapping(409, "Image is still in use",
                    "The image is used in content and cannot be deleted.");
            case STORAGE_FAILURE, IMAGE_PROCESSING_FAILED ->
                    throw new IllegalStateException("Internal failures are handled before the mapping.");
        };
    }
}
