package vn.io.ajarline.administration.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({PostgreSqlTestConfiguration.class, MediaStorageTestConfiguration.class,
        AbstractAdminAuthenticationIT.ProbeConfiguration.class})
class AdminCoverApiIT extends AbstractAdminAuthenticationIT {

    private static final String NEWS = "/api/admin/v1/news";
    private static final String SERIES = "/api/admin/v1/series";
    private static final String MODULES = "/api/admin/v1/modules";

    @Autowired
    private JdbcTemplate jdbc;

    private UUID imageId;

    @BeforeEach
    void insertAnImage() {
        cleanUp();
        imageId = MediaAssetRows.insert(
                jdbc, MediaAssetRows.sha('a'), "OWN", Instant.parse("2026-12-01T00:00:00Z"), null, null, null);
    }

    @AfterEach
    void cleanUp() {
        LearningTestData.deleteAll(jdbc);
        jdbc.update("DELETE FROM media_deletion");
        jdbc.update("DELETE FROM media_asset");
    }

    @Test
    void update_ShouldSaveCoverAndReturnItsReference_WhenNewsGetsAnExistingImage() throws Exception {
        Browser browser = authenticatedBrowser();
        String token = csrf(browser);
        String id = createNews(browser, token, null);

        HttpResponse<String> response = browser.put(NEWS + "/" + id, news(imageId.toString()), token, "\"1\"");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("ETag")).contains("\"2\"");
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("coverMediaId").asString()).isEqualTo(imageId.toString());
        assertThat(body.get("cover").get("id").asString()).isEqualTo(imageId.toString());
        assertThat(body.get("cover").get("url").asString()).startsWith("/media/");
        assertThat(body.get("cover").has("alt")).isFalse();
    }

    @Test
    void update_ShouldKeepTheEtag_WhenTheSameCoverIsSentAgain() throws Exception {
        Browser browser = authenticatedBrowser();
        String token = csrf(browser);
        String id = createNews(browser, token, imageId.toString());

        HttpResponse<String> response = browser.put(NEWS + "/" + id, news(imageId.toString()), token, "\"1\"");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("ETag")).contains("\"1\"");
    }

    @Test
    void update_ShouldReturn422WithFieldError_WhenTheImageIsNotInTheLibrary() throws Exception {
        Browser browser = authenticatedBrowser();
        String token = csrf(browser);
        String id = createNews(browser, token, null);

        HttpResponse<String> response = browser.put(
                NEWS + "/" + id, news(UUID.randomUUID().toString()), token, "\"1\"");

        assertMissingCoverProblem(response);
        JsonNode error = JSON.readTree(response.body()).get("errors").get(0);
        assertThat(error.get("field").asString()).isEqualTo("coverMediaId");
        assertThat(error.get("code").asString()).isEqualTo("MEDIA_NOT_FOUND");
        assertThat(jdbc.queryForObject(
                "SELECT revision FROM content_item WHERE id = ?::uuid", Long.class, id)).isEqualTo(1);
    }

    @Test
    void create_ShouldReturn422_WhenTheImageIsNotInTheLibrary() throws Exception {
        Browser browser = authenticatedBrowser();

        HttpResponse<String> response = browser.post(NEWS, news(UUID.randomUUID().toString()), csrf(browser));

        assertMissingCoverProblem(response);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM content_item", Long.class)).isZero();
    }

    @Test
    void update_ShouldReturn400_WhenCoverIsNotAUuid() throws Exception {
        Browser browser = authenticatedBrowser();
        String token = csrf(browser);
        String id = createNews(browser, token, null);

        HttpResponse<String> response = browser.put(NEWS + "/" + id, news("not-a-uuid"), token, "\"1\"");

        assertProblem(response, 400, "INVALID_UUID");
    }

    @Test
    void update_ShouldReturn400_WhenCoverKeyIsMissing() throws Exception {
        Browser browser = authenticatedBrowser();
        String token = csrf(browser);
        String id = createNews(browser, token, null);
        ObjectNode body = newsNode(null);
        body.remove("coverMediaId");

        HttpResponse<String> response = browser.put(
                NEWS + "/" + id, JSON.writeValueAsString(body), token, "\"1\"");

        assertProblem(response, 400, "INVALID_REQUEST");
    }

    @Test
    void create_ShouldSaveCoverAndRemoveItOnUpdate_WhenSeriesUsesAnImage() throws Exception {
        Browser browser = authenticatedBrowser();
        String token = csrf(browser);
        HttpResponse<String> created = browser.post(SERIES, series(imageId.toString()), token);
        assertThat(created.statusCode()).isEqualTo(201);
        String id = JSON.readTree(created.body()).get("id").asString();

        HttpResponse<String> removed = browser.put(SERIES + "/" + id, series(null), token, "\"1\"");

        assertThat(removed.statusCode()).isEqualTo(200);
        JsonNode body = JSON.readTree(removed.body());
        assertThat(body.get("coverMediaId").isNull()).isTrue();
        assertThat(body.get("cover").isNull()).isTrue();
        assertThat(removed.headers().firstValue("ETag")).contains("\"2\"");
    }

    @Test
    void create_ShouldReturn400_WhenModuleBodyHasACoverKey() throws Exception {
        Browser browser = authenticatedBrowser();
        ObjectNode body = JSON.createObjectNode();
        body.put("seriesId", UUID.randomUUID().toString());
        body.put("position", 1);
        body.put("title", "A module");
        body.put("slug", "a-module");
        body.putNull("summary");
        body.putNull("overviewMarkdown");
        body.putNull("coverMediaId");
        body.putArray("topicIds");

        HttpResponse<String> response = browser.post(MODULES, JSON.writeValueAsString(body), csrf(browser));

        assertProblem(response, 400, "INVALID_REQUEST");
    }

    private static void assertMissingCoverProblem(HttpResponse<String> response) {
        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/problem+json");
        assertNoStore(response);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.propertyNames()).containsExactlyInAnyOrder(
                "type", "title", "status", "detail", "code", "requestId", "errors");
        assertThat(body.get("code").asString()).isEqualTo("VALIDATION_FAILED");
        assertThat(body.get("errors")).hasSize(1);
        assertThat(body.get("errors").get(0).get("field").asString()).isEqualTo("coverMediaId");
        assertThat(body.get("errors").get(0).get("code").asString()).isEqualTo("MEDIA_NOT_FOUND");
    }

    private String createNews(Browser browser, String token, String coverId) throws Exception {
        HttpResponse<String> response = browser.post(NEWS, news(coverId), token);
        assertThat(response.statusCode()).isEqualTo(201);
        return JSON.readTree(response.body()).get("id").asString();
    }

    private String news(String coverId) throws Exception {
        return JSON.writeValueAsString(newsNode(coverId));
    }

    private ObjectNode newsNode(String coverId) {
        ObjectNode body = JSON.createObjectNode();
        body.put("title", "A news title");
        body.put("slug", "a-news-item");
        body.putNull("summary");
        body.putNull("bodyMarkdown");
        ObjectNode source = body.putObject("source");
        source.putNull("name");
        source.putNull("url");
        source.putNull("publishedAt");
        if (coverId == null) {
            body.putNull("coverMediaId");
        } else {
            body.put("coverMediaId", coverId);
        }
        body.putArray("topicIds");
        return body;
    }

    private String series(String coverId) throws Exception {
        ObjectNode body = JSON.createObjectNode();
        body.put("title", "A series");
        body.put("slug", "a-series");
        body.putNull("summary");
        body.putNull("overviewMarkdown");
        if (coverId == null) {
            body.putNull("coverMediaId");
        } else {
            body.put("coverMediaId", coverId);
        }
        body.putArray("topicIds");
        return JSON.writeValueAsString(body);
    }
}
