package vn.io.ajarline.platform.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(
        requiredProperties = {"type", "title", "status", "detail", "code", "requestId"}
)
public record ApiProblem(
        String type,
        String title,
        int status,
        String detail,
        String code,
        String requestId,
        @JsonInclude(JsonInclude.Include.NON_NULL) List<ApiFieldError> errors
) {

    public ApiProblem(String type, String title, int status, String detail, String code, String requestId) {
        this(type, title, status, detail, code, requestId, null);
    }
}
