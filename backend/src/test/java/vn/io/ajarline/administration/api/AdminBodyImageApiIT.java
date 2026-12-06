package vn.io.ajarline.administration.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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
class AdminBodyImageApiIT extends AbstractAdminAuthenticationIT {

    private static final UUID SERIES_ID = UUID.fromString("00000000-0000-0000-0000-00000000d001");

    enum Kind {
        ARTICLE("/api/admin/v1/articles", "ARTICLE", "bodyMarkdown"),
        NEWS("/api/admin/v1/news", "NEWS", "bodyMarkdown"),
        SERIES("/api/admin/v1/series", "SERIES", "overviewMarkdown"),
        MODULE("/api/admin/v1/modules", "MODULE", "overviewMarkdown");

        final String path;
        final String type;
        final String field;

        Kind(String path, String type, String field) {
            this.path = path;
            this.type = type;
            this.field = field;
        }
    }

    @Autowired
    private JdbcTemplate jdbc;

    private UUID imageId;

    @BeforeEach
    void insertAnImageAndASeries() {
        cleanUp();
        imageId = MediaAssetRows.insert(
                jdbc, MediaAssetRows.sha('a'), "OWN", Instant.parse("2026-12-01T00:00:00Z"), null, null, null);
        LearningTestData.insertSeries(jdbc, SERIES_ID, "a-parent-series");
    }

    @AfterEach
    void cleanUp() {
        LearningTestData.deleteAll(jdbc);
        jdbc.update("DELETE FROM media_deletion");
        jdbc.update("DELETE FROM media_asset");
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void create_ShouldReturn422WithAnEntryForEachSource_WhenSourcesAreNotAllowed(Kind kind) throws Exception {
        Browser browser = authenticatedBrowser();
        String markdown = "![a](https://example.com/a.png)\n\n![b](/images/b.png)";

        HttpResponse<String> response = browser.post(kind.path, body(kind, markdown), csrf(browser));

        assertImageProblem(response, kind, "IMAGE_SOURCE_NOT_ALLOWED", 2);
        assertThat(createdCount(kind)).isZero();
        assertThat(count("media_usage")).isZero();
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void create_ShouldReturn422WithAnEntryForEachId_WhenImagesAreNotInTheLibrary(Kind kind) throws Exception {
        Browser browser = authenticatedBrowser();
        String markdown = "![a](media:" + UUID.randomUUID() + ")\n\n![b](media:" + UUID.randomUUID() + ")";

        HttpResponse<String> response = browser.post(kind.path, body(kind, markdown), csrf(browser));

        assertImageProblem(response, kind, "MEDIA_NOT_FOUND", 2);
        assertThat(createdCount(kind)).isZero();
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void update_ShouldReturn422AndChangeNothing_WhenAnImageIsNotAllowed(Kind kind) throws Exception {
        Browser browser = authenticatedBrowser();
        String token = csrf(browser);
        String id = create(browser, token, kind, "# Plain");

        HttpResponse<String> response = browser.put(
                kind.path + "/" + id, body(kind, "![a](https://example.com/a.png)"), token, "\"1\"");

        assertImageProblem(response, kind, "IMAGE_SOURCE_NOT_ALLOWED", 1);
        assertThat(jdbc.queryForObject(
                "SELECT revision FROM content_item WHERE id = ?::uuid", Long.class, id)).isEqualTo(1);
        assertThat(count("media_usage")).isZero();
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void update_ShouldKeepTheMarkdownAsWritten_WhenTheImageIsInTheLibrary(Kind kind) throws Exception {
        Browser browser = authenticatedBrowser();
        String token = csrf(browser);
        String id = create(browser, token, kind, "# Plain");
        String markdown = "![The alt](media:" + imageId.toString().toUpperCase() + " \"A caption\")";

        HttpResponse<String> response = browser.put(kind.path + "/" + id, body(kind, markdown), token, "\"1\"");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(response.body()).get(kind.field).asString()).isEqualTo(markdown);
        assertThat(jdbc.queryForList(
                "SELECT media_id FROM media_usage WHERE content_id = ?::uuid", UUID.class, id))
                .containsExactly(imageId);
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void detail_ShouldHaveTheImagesOfTheSavedText_WhenTheTextHasALibraryImage(Kind kind) throws Exception {
        Browser browser = authenticatedBrowser();
        String token = csrf(browser);
        String id = create(browser, token, kind, "# Plain");
        assertThat(JSON.readTree(browser.get(kind.path + "/" + id).body()).get("media").size()).isZero();

        HttpResponse<String> saved = browser.put(
                kind.path + "/" + id, body(kind, "![The alt](media:" + imageId + ")"), token, "\"1\"");
        JsonNode read = JSON.readTree(browser.get(kind.path + "/" + id).body());

        assertThat(JSON.readTree(saved.body()).get("media").propertyNames()).containsExactly(imageId.toString());
        assertThat(read.get("media").get(imageId.toString()).get("id").asString()).isEqualTo(imageId.toString());
    }

    private String create(Browser browser, String token, Kind kind, String markdown) throws Exception {
        HttpResponse<String> response = browser.post(kind.path, body(kind, markdown), token);
        assertThat(response.statusCode()).isEqualTo(201);
        return JSON.readTree(response.body()).get("id").asString();
    }

    private static void assertImageProblem(HttpResponse<String> response, Kind kind, String code, int entries) {
        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/problem+json");
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("code").asString()).isEqualTo("VALIDATION_FAILED");
        assertThat(body.get("errors")).hasSize(entries);
        for (JsonNode error : body.get("errors")) {
            assertThat(error.get("field").asString()).isEqualTo(kind.field);
            assertThat(error.get("code").asString()).isEqualTo(code);
            assertThat(error.get("message").asString()).isNotBlank();
        }
    }

    /**
     * Counts the items of the kind, except the parent Series that the test inserts itself.
     */
    private long createdCount(Kind kind) {
        return count("content_item WHERE type = '" + kind.type + "' AND id <> '" + SERIES_ID + "'");
    }

    private long count(String fromAndWhere) {
        return jdbc.queryForObject("SELECT count(*) FROM " + fromAndWhere, Long.class);
    }

    private static String body(Kind kind, String markdown) {
        ObjectNode body = JSON.createObjectNode();
        body.put("title", "A title");
        body.put("slug", "a-slug-" + kind.name().toLowerCase());
        body.putNull("summary");
        body.put(kind.field, markdown);
        switch (kind) {
            case ARTICLE -> {
                body.putNull("moduleId");
                body.putNull("position");
            }
            case NEWS -> {
                ObjectNode source = body.putObject("source");
                source.putNull("name");
                source.putNull("url");
                source.putNull("publishedAt");
                body.putNull("coverMediaId");
            }
            case SERIES -> body.putNull("coverMediaId");
            case MODULE -> {
                body.put("seriesId", SERIES_ID.toString());
                body.put("position", 1);
            }
        }
        body.putArray("topicIds");
        return JSON.writeValueAsString(body);
    }
}
