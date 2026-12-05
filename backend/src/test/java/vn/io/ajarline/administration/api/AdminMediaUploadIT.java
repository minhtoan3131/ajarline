package vn.io.ajarline.administration.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import vn.io.ajarline.support.ImageFixtures;
import vn.io.ajarline.support.LibvipsRequirement;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({PostgreSqlTestConfiguration.class, MediaStorageTestConfiguration.class,
        AbstractAdminAuthenticationIT.ProbeConfiguration.class})
class AdminMediaUploadIT extends AbstractAdminAuthenticationIT {

    private static final String MEDIA = "/api/admin/v1/media";
    private static final String OWN_METADATA =
            "{\"license\":\"OWN\",\"credit\":null,\"sourceUrl\":null,\"altDefault\":\"A lamp\",\"note\":null}";
    private static final String SVG =
            "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 120 80\"><rect width=\"10\" height=\"10\"/></svg>";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeAll
    static void requireLibvips() {
        LibvipsRequirement.check();
    }

    @BeforeEach
    void clearTables() {
        jdbcTemplate.update("DELETE FROM media_deletion");
        jdbcTemplate.update("DELETE FROM media_asset");
    }

    private HttpResponse<String> upload(byte[] file, String metadata) throws Exception {
        Browser browser = authenticatedBrowser();
        return upload(browser, csrf(browser), file, metadata);
    }

    private HttpResponse<String> upload(Browser browser, String token, byte[] file, String metadata)
            throws Exception {
        MultipartBody body = new MultipartBody()
                .file("file", "any-name.bin", "application/octet-stream", file)
                .text("metadata", "application/json", metadata);
        return browser.postMultipart(MEDIA, body, token);
    }

    private int rowCount() {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM media_asset", Integer.class);
    }

    private String sha256(byte[] data) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
    }

    @Test
    void upload_ShouldCreateImage_WhenJpegHasExifOrientation() throws Exception {
        byte[] jpeg = ImageFixtures.jpegWithMetadata(300, 200, 6);
        String sha = sha256(jpeg);

        HttpResponse<String> response = upload(jpeg, OWN_METADATA);

        assertThat(response.statusCode()).isEqualTo(201);
        assertNoStore(response);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.propertyNames()).containsExactlyInAnyOrder(
                "id", "url", "srcset", "width", "height", "credit", "kind", "originalMime", "bytes",
                "sha256", "license", "sourceUrl", "altDefault", "note", "variantPolicy", "usages", "createdAt",
                "updatedAt");
        assertThat(response.headers().firstValue("Location")).contains(MEDIA + "/" + body.get("id").asString());
        assertThat(body.get("width").asInt()).isEqualTo(200);
        assertThat(body.get("height").asInt()).isEqualTo(300);
        assertThat(body.get("kind").asString()).isEqualTo("RASTER");
        assertThat(body.get("sha256").asString()).isEqualTo(sha);
        assertThat(body.get("bytes").asLong()).isEqualTo(jpeg.length);
        assertThat(body.get("variantPolicy").asString()).isEqualTo("v1");
        assertThat(body.get("credit").isNull()).isTrue();
        assertThat(body.get("sourceUrl").isNull()).isTrue();
        assertThat(body.get("usages").isArray()).isTrue();
        assertThat(body.get("usages")).isEmpty();
        String aa = sha.substring(0, 2);
        assertThat(body.get("url").asString()).isEqualTo("/media/" + aa + "/" + sha + "-w200.webp");
        assertThat(body.get("srcset").asString()).isEqualTo("/media/" + aa + "/" + sha + "-w200.webp 200w");
        Path root = MediaStorageTestConfiguration.storageRoot();
        assertThat(root.resolve("originals/" + aa + "/" + sha + ".jpg")).exists();
        assertThat(root.resolve("public/" + aa + "/" + sha + "-w200.webp")).exists();
        assertThat(rowCount()).isEqualTo(1);
    }

    @Test
    void upload_ShouldReturnSourceUrlWithoutCredit_WhenOwnImageHasOnlyASource() throws Exception {
        String metadata = "{\"license\":\"OWN\",\"credit\":null,\"sourceUrl\":\"https://example.com/origin\","
                + "\"altDefault\":null,\"note\":null}";

        HttpResponse<String> response = upload(ImageFixtures.jpeg(60, 40), metadata);

        assertThat(response.statusCode()).isEqualTo(201);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("credit").isNull()).isTrue();
        assertThat(body.get("sourceUrl").asString()).isEqualTo("https://example.com/origin");
    }

    @Test
    void upload_ShouldReturnExistingImageUnchanged_WhenSameImageIsUploadedAgain() throws Exception {
        byte[] jpeg = ImageFixtures.jpeg(100, 80);
        Browser browser = authenticatedBrowser();
        String token = csrf(browser);
        HttpResponse<String> first = upload(browser, token, jpeg, OWN_METADATA);
        String other = "{\"license\":\"CC0\",\"credit\":\"Someone\",\"sourceUrl\":\"https://example.com/a\","
                + "\"altDefault\":\"Other\",\"note\":null}";

        HttpResponse<String> second = upload(browser, token, jpeg, other);

        assertThat(first.statusCode()).isEqualTo(201);
        assertThat(second.statusCode()).isEqualTo(200);
        JsonNode body = JSON.readTree(second.body());
        assertThat(body.get("id").asString()).isEqualTo(JSON.readTree(first.body()).get("id").asString());
        assertThat(body.get("license").asString()).isEqualTo("OWN");
        assertThat(body.get("altDefault").asString()).isEqualTo("A lamp");
        assertThat(rowCount()).isEqualTo(1);
    }

    @Test
    void upload_ShouldCreateSvgWithoutVariants_WhenSvgPassesTheAllowlist() throws Exception {
        HttpResponse<String> response = upload(SVG.getBytes(StandardCharsets.UTF_8), OWN_METADATA);

        assertThat(response.statusCode()).isEqualTo(201);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("kind").asString()).isEqualTo("SVG");
        assertThat(body.get("srcset").isNull()).isTrue();
        assertThat(body.get("url").asString()).endsWith(".svg");
        assertThat(body.get("width").asInt()).isEqualTo(120);
        assertThat(body.get("height").asInt()).isEqualTo(80);
        assertThat(body.get("originalMime").asString()).isEqualTo("image/svg+xml");
    }

    @Test
    void upload_ShouldRejectSvg_WhenItHasAScriptElement() throws Exception {
        String svg = SVG.replace("<rect", "<script/><rect");

        HttpResponse<String> response = upload(svg.getBytes(StandardCharsets.UTF_8), OWN_METADATA);

        assertProblemWithErrors(response, 422, "SVG_NOT_ALLOWED", List.of("script"));
        assertThat(rowCount()).isZero();
    }

    @Test
    void upload_ShouldReportEveryWrongField_WhenMetadataBreaksTheLicenseRule() throws Exception {
        String metadata = "{\"license\":\"UNSPLASH\",\"credit\":null,\"sourceUrl\":null,"
                + "\"altDefault\":null,\"note\":null}";

        HttpResponse<String> response = upload(ImageFixtures.jpeg(40, 40), metadata);

        assertProblemWithErrors(response, 422, "VALIDATION_FAILED", List.of("credit", "sourceUrl"));
        assertThat(rowCount()).isZero();
    }

    @Test
    void upload_ShouldRejectFile_WhenBytesAreNotAnImage() throws Exception {
        HttpResponse<String> response = upload("just text".getBytes(StandardCharsets.UTF_8), OWN_METADATA);

        assertProblem(response, 422, "UNSUPPORTED_IMAGE_TYPE");
    }

    @Test
    void upload_ShouldRejectFile_WhenJpegIsCut() throws Exception {
        byte[] cut = ImageFixtures.truncated(ImageFixtures.noisyJpeg(600, 400));

        HttpResponse<String> response = upload(cut, OWN_METADATA);

        assertProblem(response, 422, "IMAGE_UNREADABLE");
        assertThat(rowCount()).isZero();
    }

    @Test
    void upload_ShouldReturn400_WhenMetadataHasAnUnknownKeyOrBadJson() throws Exception {
        String extraKey = "{\"license\":\"OWN\",\"credit\":null,\"sourceUrl\":null,"
                + "\"altDefault\":null,\"note\":null,\"kind\":\"SVG\"}";

        assertProblem(upload(ImageFixtures.jpeg(40, 40), extraKey), 400, "INVALID_REQUEST");
        assertProblem(upload(ImageFixtures.jpeg(40, 40), "{not json"), 400, "INVALID_REQUEST");
    }

    @Test
    void upload_ShouldReturn400_WhenMetadataPartIsMissing() throws Exception {
        Browser browser = authenticatedBrowser();
        MultipartBody body = new MultipartBody()
                .file("file", "a.jpg", "image/jpeg", ImageFixtures.jpeg(20, 20));

        HttpResponse<String> response = browser.postMultipart(MEDIA, body, csrf(browser));

        assertProblem(response, 400, "INVALID_REQUEST");
    }

    @Test
    void upload_ShouldReturn415_WhenBodyIsNotMultipart() throws Exception {
        Browser browser = authenticatedBrowser();

        HttpResponse<String> response = browser.post(MEDIA, OWN_METADATA, csrf(browser));

        assertProblem(response, 415, "UNSUPPORTED_MEDIA_TYPE");
    }

    @Test
    void upload_ShouldReturn413_WhenRequestIsLargerThanFifteenMebibytes() throws Exception {
        byte[] big = new byte[16 * 1024 * 1024];

        HttpResponse<String> response = upload(big, OWN_METADATA);

        assertProblem(response, 413, "REQUEST_TOO_LARGE");
    }

    @Test
    void upload_ShouldCreateNewRowAndRemoveDeletionMark_WhenDeletedImageIsUploadedAgain() throws Exception {
        byte[] jpeg = ImageFixtures.jpeg(90, 60);
        String sha = sha256(jpeg);
        Browser browser = authenticatedBrowser();
        String token = csrf(browser);
        assertThat(upload(browser, token, jpeg, OWN_METADATA).statusCode()).isEqualTo(201);
        jdbcTemplate.update("DELETE FROM media_asset");
        jdbcTemplate.update("INSERT INTO media_deletion(sha256, deleted_at) VALUES (?, now())", sha);

        HttpResponse<String> response = upload(browser, token, jpeg, OWN_METADATA);

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM media_deletion", Integer.class)).isZero();
        String aa = sha.substring(0, 2);
        assertThat(MediaStorageTestConfiguration.storageRoot().resolve("originals/" + aa + "/" + sha + ".jpg"))
                .exists();
    }

    private void assertProblemWithErrors(
            HttpResponse<String> response, int status, String code, List<String> fields) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/problem+json");
        assertNoStore(response);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("code").asString()).isEqualTo(code);
        assertThat(body.get("requestId").asString()).isNotBlank();
        JsonNode errors = body.get("errors");
        assertThat(errors.isArray()).isTrue();
        assertThat(StreamSupport.stream(errors.spliterator(), false).map(error -> error.get("field").asString()))
                .containsExactlyInAnyOrderElementsOf(fields);
        errors.forEach(error -> assertThat(error.propertyNames())
                .containsExactlyInAnyOrder("field", "code", "message"));
    }
}
