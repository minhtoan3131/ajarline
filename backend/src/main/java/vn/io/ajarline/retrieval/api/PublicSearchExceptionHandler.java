package vn.io.ajarline.retrieval.api;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import vn.io.ajarline.platform.web.ApiProblem;
import vn.io.ajarline.platform.web.ApiProblemWriter;
import vn.io.ajarline.platform.web.ApiQueryException;
import vn.io.ajarline.platform.web.ApiRequestFilter;
import vn.io.ajarline.retrieval.application.RetrievalUnavailableException;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = PublicSearchController.class)
public class PublicSearchExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(PublicSearchExceptionHandler.class);

    private final ApiProblemWriter problems;

    public PublicSearchExceptionHandler(ApiProblemWriter problems) {
        this.problems = problems;
    }

    @ExceptionHandler(ApiQueryException.class)
    ResponseEntity<ApiProblem> invalidQuery(
            ApiQueryException exception, HttpServletRequest request) {
        return problems.response(
                request,
                400,
                exception.code(),
                exception.title(),
                exception.getMessage());
    }

    // The search service already logged the cause. The response does not tell it.
    @ExceptionHandler(RetrievalUnavailableException.class)
    ResponseEntity<ApiProblem> unavailable(HttpServletRequest request) {
        return problems.response(
                request,
                503,
                "RETRIEVAL_UNAVAILABLE",
                "Search is unavailable",
                "Search is unavailable. Try again later.");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiProblem> unexpected(Exception exception, HttpServletRequest request) {
        log.error("Search request failed. requestId={}",
                request.getAttribute(ApiRequestFilter.REQUEST_ID_ATTRIBUTE), exception);
        return problems.response(
                request,
                500,
                "INTERNAL_ERROR",
                "Unexpected internal failure",
                "Unexpected internal failure.");
    }
}
