package vn.io.ajarline.administration.api;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaOperationException;
import vn.io.ajarline.platform.web.ApiFieldError;
import vn.io.ajarline.platform.web.ApiProblem;
import vn.io.ajarline.platform.web.ApiProblemWriter;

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
        return problems.response(request, 422, code.name(), mapping.title, mapping.detail, errors);
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    ResponseEntity<ApiProblem> missingPart(HttpServletRequest request) {
        return problems.response(
                request, 400, "INVALID_REQUEST", "Request is invalid",
                "The request must have a file part and a metadata part.");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ApiProblem> unsupportedMediaType(HttpServletRequest request) {
        return problems.response(
                request, 415, "UNSUPPORTED_MEDIA_TYPE",
                "Unsupported media type", "Use multipart/form-data.");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiProblem> unexpected(Exception exception, HttpServletRequest request) {
        LOG.error("Unexpected failure in the media upload", exception);
        return internalError(request);
    }

    private ResponseEntity<ApiProblem> internalError(HttpServletRequest request) {
        return problems.response(
                request, 500, "INTERNAL_ERROR",
                "Unexpected internal failure", "Unexpected internal failure.");
    }

    private record ProblemMapping(String title, String detail) {
    }

    private ProblemMapping mapping(MediaFailureCode code) {
        return switch (code) {
            case VALIDATION_FAILED -> new ProblemMapping("Request validation failed",
                    "One or more fields are invalid.");
            case UNSUPPORTED_IMAGE_TYPE -> new ProblemMapping("Image type is not supported",
                    "Only JPEG, PNG, WebP and SVG images are accepted.");
            case IMAGE_UNREADABLE -> new ProblemMapping("Image cannot be read",
                    "The file is damaged or is not a valid image.");
            case IMAGE_TOO_LARGE_DIMENSIONS -> new ProblemMapping("Image is too large",
                    "The image must be at most 40 megapixels and 12000 pixels on each side.");
            case SVG_NOT_ALLOWED -> new ProblemMapping("SVG has parts that are not allowed",
                    "The SVG file has elements or attributes that are not allowed.");
            case STORAGE_FAILURE, IMAGE_PROCESSING_FAILED ->
                    throw new IllegalStateException("Internal failures are handled before the mapping.");
        };
    }
}
