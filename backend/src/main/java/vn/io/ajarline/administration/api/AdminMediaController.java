package vn.io.ajarline.administration.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.io.ajarline.media.contract.MediaEditor;
import vn.io.ajarline.media.contract.MediaPage;
import vn.io.ajarline.media.contract.MediaReader;
import vn.io.ajarline.media.contract.MediaRemover;
import vn.io.ajarline.media.contract.MediaUploadInput;
import vn.io.ajarline.media.contract.MediaUploadResult;
import vn.io.ajarline.media.contract.MediaUploader;
import vn.io.ajarline.media.contract.MediaView;
import vn.io.ajarline.platform.web.OpenApiConfiguration;

@Tag(name = "Admin Media", description = "Authenticated media library operations.")
@SecurityRequirement(name = OpenApiConfiguration.ADMIN_SESSION)
@RestController
@RequestMapping("api/admin/v1/media")
public class AdminMediaController {
    private static final String BASE_PATH = "/api/admin/v1/media";

    private final MediaUploader uploader;
    private final MediaReader reader;
    private final MediaEditor editor;
    private final MediaRemover remover;
    private final ObjectMapper mapper;

    public AdminMediaController(MediaUploader uploader, MediaReader reader, MediaEditor editor,
                                MediaRemover remover, ObjectMapper mapper) {
        this.uploader = uploader;
        this.reader = reader;
        this.editor = editor;
        this.remover = remover;
        this.mapper = mapper;
    }

    @Operation(
            operationId = "uploadMedia",
            summary = "Upload one image with its information",
            description = "Multipart request with a file part named file (up to 15 MiB) and a JSON part named metadata.")
    @Parameter(
            name = "X-CSRF-TOKEN",
            in = ParameterIn.HEADER,
            required = true,
            description = "Current CSRF token for the authenticated session.")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Image created",
                    useReturnTypeSchema = true,
                    headers = @Header(name = "Location", description = "Created Admin media URL")),
            @ApiResponse(
                    responseCode = "200",
                    description = "The same image was already in the library; the existing image is returned unchanged",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = MediaAdminResponse.class))),
            @ApiResponse(responseCode = "400", description = "A part is missing or the metadata shape is invalid"),
            @ApiResponse(responseCode = "401", description = "Authentication is required"),
            @ApiResponse(responseCode = "403", description = "CSRF proof is missing or invalid"),
            @ApiResponse(responseCode = "413", description = "The request is larger than 15 MiB"),
            @ApiResponse(responseCode = "415", description = "Content type is not multipart/form-data"),
            @ApiResponse(
                    responseCode = "422",
                    description = "Metadata or image is not valid: VALIDATION_FAILED, UNSUPPORTED_IMAGE_TYPE, "
                            + "IMAGE_UNREADABLE, IMAGE_TOO_LARGE_DIMENSIONS or SVG_NOT_ALLOWED")
    })
    @PostMapping(
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<MediaAdminResponse> upload(
            @RequestPart("file") MultipartFile file,
            @Parameter(content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = MediaMetadataEditable.class)))
            @RequestPart("metadata") String metadata) {
        MediaMetadataEditable editable = MediaMetadataEditable.parse(readJson(metadata));

        MediaUploadResult result;
        try (InputStream stream = file.getInputStream()) {
            result = uploader.upload(new MediaUploadInput(stream, editable.toInput()));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }

        MediaAdminResponse body = MediaAdminResponse.from(result.view());
        if (result.created()) {
            URI location = URI.create(BASE_PATH + "/" + body.id());
            return ResponseEntity.created(location)
                    .cacheControl(CacheControl.noStore())
                    .body(body);
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(body);
    }

    @Operation(
            operationId = "listAdminMedia",
            summary = "List and filter the images of the library")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "One page, newest image first and then by id",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "A query value is invalid"),
            @ApiResponse(responseCode = "401", description = "Authentication is required")
    })
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MediaAdminListResponse> list(
            @Parameter(
                    description = "Comma-separated licenses: OWN, CC0, UNSPLASH, CC_BY, CC_BY_SA, PERMISSION. "
                            + "No value means every license.",
                    schema = @Schema(type = "string"))
            @RequestParam(required = false) String licenses,
            @Parameter(
                    description = "Literal, case-insensitive text searched in the alt text, the credit and the note.",
                    schema = @Schema(type = "string", minLength = 1, maxLength = 300))
            @RequestParam(required = false) String q,
            @Parameter(
                    description = "Zero-based page number.",
                    schema = @Schema(type = "integer", minimum = "0", defaultValue = "0"))
            @RequestParam(required = false) String page,
            @Parameter(
                    description = "Number of images per page.",
                    schema = @Schema(type = "integer", minimum = "1", maximum = "100", defaultValue = "24"))
            @RequestParam(required = false) String pageSize) {
        // The query shape is checked first, so a bad query never reaches the database.
        MediaListParams params = MediaListParams.parse(licenses, q, page, pageSize);
        MediaPage result = reader.list(params.toQuery());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(MediaAdminListResponse.from(result));
    }

    @Operation(
            operationId = "getAdminMedia",
            summary = "Read one image with its information and the places that use it")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Image returned", useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "Image id is not a valid UUID"),
            @ApiResponse(responseCode = "401", description = "Authentication is required"),
            @ApiResponse(responseCode = "404", description = "Image was not found")
    })
    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MediaAdminResponse> get(@PathVariable UUID id) {
        MediaView view = reader.get(id);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(MediaAdminResponse.from(view));
    }

    @Operation(
            operationId = "updateMedia",
            summary = "Replace the information of an image")
    @Parameter(
            name = "X-CSRF-TOKEN",
            in = ParameterIn.HEADER,
            required = true,
            description = "Current CSRF token for the authenticated session.")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Image updated, or returned unchanged when no value differs",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "Request shape, JSON or UUID is invalid"),
            @ApiResponse(responseCode = "401", description = "Authentication is required"),
            @ApiResponse(responseCode = "403", description = "CSRF proof is missing or invalid"),
            @ApiResponse(responseCode = "404", description = "Image was not found"),
            @ApiResponse(responseCode = "415", description = "Content type is not supported"),
            @ApiResponse(responseCode = "422", description = "The information is not valid")
    })
    @PutMapping(
            value = "/{id}",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<MediaAdminResponse> update(
            @PathVariable UUID id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = MediaMetadataEditable.class)))
            @RequestBody(required = false) JsonNode body) {
        MediaMetadataEditable editable = MediaMetadataEditable.parse(body);
        MediaView updated = editor.replace(id, editable.toInput());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(MediaAdminResponse.from(updated));
    }

    @Operation(
            operationId = "deleteMedia",
            summary = "Delete an image that is not used")
    @Parameter(
            name = "X-CSRF-TOKEN",
            in = ParameterIn.HEADER,
            required = true,
            description = "Current CSRF token for the authenticated session.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Image deleted"),
            @ApiResponse(responseCode = "400", description = "Image id is not a valid UUID, or the body is not empty"),
            @ApiResponse(responseCode = "401", description = "Authentication is required"),
            @ApiResponse(responseCode = "403", description = "CSRF proof is missing or invalid"),
            @ApiResponse(responseCode = "404", description = "Image was not found"),
            @ApiResponse(responseCode = "409", description = "Image is still in use")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @Parameter(hidden = true) HttpServletRequest request) throws IOException {
        requireEmptyBody(request);
        remover.delete(id);
        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }

    private void requireEmptyBody(HttpServletRequest request) throws IOException {
        if (request.getInputStream().read() != -1) {
            throw AdminApiException.invalidRequest("Request body must be empty.");
        }
    }

    private JsonNode readJson(String text) {
        try {
            return mapper.readTree(text);
        } catch (JacksonException exception) {
            throw AdminApiException.invalidRequest("The metadata part is not valid JSON.");
        }
    }
}
