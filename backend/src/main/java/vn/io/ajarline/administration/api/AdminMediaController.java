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
import java.net.URI;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.io.ajarline.media.contract.MediaUploadInput;
import vn.io.ajarline.media.contract.MediaUploadResult;
import vn.io.ajarline.media.contract.MediaUploader;
import vn.io.ajarline.platform.web.OpenApiConfiguration;

@Tag(name = "Admin Media", description = "Authenticated media library operations.")
@SecurityRequirement(name = OpenApiConfiguration.ADMIN_SESSION)
@RestController
@RequestMapping("api/admin/v1/media")
public class AdminMediaController {
    private static final String BASE_PATH = "/api/admin/v1/media";

    private final MediaUploader uploader;
    private final ObjectMapper mapper;

    public AdminMediaController(MediaUploader uploader, ObjectMapper mapper) {
        this.uploader = uploader;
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

    private JsonNode readJson(String text) {
        try {
            return mapper.readTree(text);
        } catch (JacksonException exception) {
            throw AdminApiException.invalidRequest("The metadata part is not valid JSON.");
        }
    }
}
