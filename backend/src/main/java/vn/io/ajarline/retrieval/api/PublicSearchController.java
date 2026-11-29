package vn.io.ajarline.retrieval.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.Explode;
import io.swagger.v3.oas.annotations.enums.ParameterStyle;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import jakarta.servlet.http.HttpServletRequest;
import vn.io.ajarline.platform.web.ApiRequestFilter;
import vn.io.ajarline.retrieval.application.SearchOutcome;
import vn.io.ajarline.retrieval.application.SearchService;
import vn.io.ajarline.retrieval.model.SearchRequest;

@Tag(name = "Public Search", description = "Anonymous search over public content.")
@RestController
@RequestMapping("/api/v1/search")
public class PublicSearchController {

    private final SearchService searchService;

    public PublicSearchController(SearchService searchService) {
        this.searchService = searchService;
    }

    @Operation(
            operationId = "searchContent",
            summary = "Search public Ajarline content",
            description = "Cross-content search over public Article, Module, Series and News. "
                    + "Explicit types are a hard constraint. No total counts or ranking internals are returned.")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Search completed. noRelevantResult and degraded are independent state flags.",
                    useReturnTypeSchema = true),
            @ApiResponse(
                    responseCode = "400",
                    description = "Search request is invalid. Possible code(s): INVALID_SEARCH_QUERY, "
                            + "INVALID_RESULT_TYPE, INVALID_PAGE, INVALID_PAGE_SIZE."),
            @ApiResponse(
                    responseCode = "503",
                    description = "Search cannot give a safe answer now. "
                            + "Possible code(s): RETRIEVAL_UNAVAILABLE.")
    })
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SearchResponse> search(
            @Parameter(
                    required = true,
                    description = "Trimmed search query. Blank-after-trim is invalid.",
                    schema = @Schema(type = "string", minLength = 1, maxLength = 300))
            @RequestParam(required = false) String q,
            @Parameter(
                    description = "Comma-separated result types. Absent means every type.",
                    style = ParameterStyle.FORM,
                    explode = Explode.FALSE,
                    array = @ArraySchema(
                            uniqueItems = true,
                            schema = @Schema(allowableValues = {"article", "module", "series", "news"})))
            @RequestParam(required = false) String types,
            @Parameter(
                    description = "Zero-based page number.",
                    schema = @Schema(type = "integer", minimum = "0", defaultValue = "0"))
            @RequestParam(required = false) String page,
            @Parameter(
                    description = "Number of results per page.",
                    schema = @Schema(type = "integer", minimum = "1", maximum = "50", defaultValue = "10"))
            @RequestParam(required = false) String size,
            HttpServletRequest servletRequest) {
        // The query shape is checked first, so a bad request never reaches the database.
        SearchQuery query = SearchQuery.parse(q, types, page, size);
        SearchOutcome outcome = searchService.search(new SearchRequest(
                (String) servletRequest.getAttribute(ApiRequestFilter.REQUEST_ID_ATTRIBUTE),
                query.query(),
                query.contentTypes(),
                query.page(),
                query.size()));
        // A publish or an unpublish must show in the next search, so nothing may be cached.
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(SearchResponse.from(query, outcome.page()));
    }
}
