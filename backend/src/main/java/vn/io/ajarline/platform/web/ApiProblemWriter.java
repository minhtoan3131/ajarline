package vn.io.ajarline.platform.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class ApiProblemWriter {

    private final ObjectMapper mapper;

    public ApiProblemWriter(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public ResponseEntity<ApiProblem> response(
            HttpServletRequest request,
            int status,
            String code,
            String title,
            String detail) {
        return response(request, status, code, title, detail, null);
    }

    public ResponseEntity<ApiProblem> response(
            HttpServletRequest request,
            int status,
            String code,
            String title,
            String detail,
            List<ApiFieldError> errors) {
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .cacheControl(CacheControl.noStore())
                .body(body(request, status, code, title, detail, errors));
    }

    public void write(
            HttpServletRequest request,
            HttpServletResponse response,
            int status,
            String code,
            String title,
            String detail) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setHeader("Cache-Control", "no-store");
        mapper.writeValue(
                response.getOutputStream(),
                body(request, status, code, title, detail, null));
    }

    private ApiProblem body(
            HttpServletRequest request,
            int status,
            String code,
            String title,
            String detail,
            List<ApiFieldError> errors) {
        return new ApiProblem(
                "about:blank",
                title,
                status,
                detail,
                code,
                (String) request.getAttribute(ApiRequestFilter.REQUEST_ID_ATTRIBUTE),
                errors);
    }
}
