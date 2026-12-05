package vn.io.ajarline.administration.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({PostgreSqlTestConfiguration.class, MediaStorageTestConfiguration.class,
        AbstractAdminAuthenticationIT.ProbeConfiguration.class})
class AdminMediaUpdateIT extends AbstractAdminAuthenticationIT {

    private static final String MEDIA = "/api/admin/v1/media";
    private static final String SAME_VALUES = "{\"license\":\"CC_BY\",\"credit\":\"Lin\","
            + "\"sourceUrl\":\"https://example.com/source\",\"altDefault\":\"Old alt\",\"note\":\"Old note\"}";
    private static final String NEW_VALUES = "{\"license\":\"CC0\",\"credit\":\"Mai\","
            + "\"sourceUrl\":\"https://example.com/new\",\"altDefault\":\"New alt\",\"note\":null}";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID id;

    @BeforeEach
    void clearTablesAndInsertOneImage() {
        jdbcTemplate.update("DELETE FROM media_deletion");
        jdbcTemplate.update("DELETE FROM media_asset");
        id = MediaAssetRows.insert(jdbcTemplate, MediaAssetRows.sha('a'), "CC_BY",
                Instant.parse("2026-12-01T00:00:00Z"), "Old alt", "Lin", "Old note");
    }

    private HttpResponse<String> put(String path, String body) throws Exception {
        Browser browser = authenticatedBrowser();
        return browser.put(path, body, csrf(browser), null);
    }

    private String updatedAt() {
        return jdbcTemplate.queryForObject(
                "SELECT updated_at::text FROM media_asset WHERE id = ?", String.class, id);
    }

    @Test
    void update_ShouldReplaceTheFiveValuesAndKeepTheRest_WhenBodyIsValid() throws Exception {
        Browser browser = authenticatedBrowser();
        JsonNode before = JSON.readTree(browser.get(MEDIA + "/" + id).body());

        HttpResponse<String> response = browser.put(MEDIA + "/" + id, NEW_VALUES, csrf(browser), null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertNoStore(response);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("license").asString()).isEqualTo("CC0");
        assertThat(body.get("credit").get("text").asString()).isEqualTo("Mai");
        assertThat(body.get("credit").get("url").asString()).isEqualTo("https://example.com/new");
        assertThat(body.get("sourceUrl").asString()).isEqualTo("https://example.com/new");
        assertThat(body.get("altDefault").asString()).isEqualTo("New alt");
        assertThat(body.get("note").isNull()).isTrue();
        for (String untouched : List.of("id", "url", "srcset", "width", "height", "kind", "originalMime",
                "bytes", "sha256", "variantPolicy", "createdAt")) {
            assertThat(body.get(untouched)).as(untouched).isEqualTo(before.get(untouched));
        }
        assertThat(jdbcTemplate.queryForObject(
                "SELECT updated_at > created_at FROM media_asset WHERE id = ?", Boolean.class, id)).isTrue();
    }

    @Test
    void update_ShouldKeepUpdatedAt_WhenValuesAreTheSame() throws Exception {
        String before = updatedAt();

        HttpResponse<String> response = put(MEDIA + "/" + id, SAME_VALUES);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(updatedAt()).isEqualTo(before);
    }

    @Test
    void update_ShouldReportEveryWrongField_WhenLicenseRuleIsBroken() throws Exception {
        String before = updatedAt();
        String body = "{\"license\":\"UNSPLASH\",\"credit\":null,\"sourceUrl\":null,\"altDefault\":null,\"note\":null}";

        HttpResponse<String> response = put(MEDIA + "/" + id, body);

        // A 422 also carries errors[], so the strict problem check is not used here.
        assertThat(response.statusCode()).isEqualTo(422);
        JsonNode problem = JSON.readTree(response.body());
        assertThat(problem.get("code").asString()).isEqualTo("VALIDATION_FAILED");
        JsonNode errors = problem.get("errors");
        assertThat(StreamSupport.stream(errors.spliterator(), false).map(error -> error.get("field").asString()))
                .containsExactlyInAnyOrder("credit", "sourceUrl");
        assertThat(updatedAt()).isEqualTo(before);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT license FROM media_asset WHERE id = ?", String.class, id)).isEqualTo("CC_BY");
    }

    @Test
    void update_ShouldReturn400_WhenBodyHasAnUnknownOrMissingKey() throws Exception {
        String unknownKey = "{\"license\":\"OWN\",\"credit\":null,\"sourceUrl\":null,\"altDefault\":null,"
                + "\"note\":null,\"kind\":\"SVG\"}";
        String missingKey = "{\"license\":\"OWN\",\"credit\":null,\"sourceUrl\":null,\"altDefault\":null}";
        String notAnObject = "[]";

        assertProblem(put(MEDIA + "/" + id, unknownKey), 400, "INVALID_REQUEST");
        assertProblem(put(MEDIA + "/" + id, missingKey), 400, "INVALID_REQUEST");
        assertProblem(put(MEDIA + "/" + id, notAnObject), 400, "INVALID_REQUEST");
    }

    @Test
    void update_ShouldReturn400_WhenBodyIsEmptyOrNotJson() throws Exception {
        Browser browser = authenticatedBrowser();
        String token = csrf(browser);

        assertProblem(browser.put(MEDIA + "/" + id, null, token, null), 400, "INVALID_REQUEST");
        assertProblem(browser.put(MEDIA + "/" + id, "{not json", token, null), 400, "MALFORMED_JSON");
    }

    @Test
    void update_ShouldReturn415_WhenContentTypeIsNotJson() throws Exception {
        Browser browser = authenticatedBrowser();

        HttpResponse<String> response = browser.send(
                "PUT", MEDIA + "/" + id, NEW_VALUES, csrf(browser), "text/plain");

        assertProblem(response, 415, "UNSUPPORTED_MEDIA_TYPE");
    }

    @Test
    void update_ShouldReturn404_WhenNoImageHasTheId() throws Exception {
        HttpResponse<String> response = put(MEDIA + "/" + UUID.randomUUID(), NEW_VALUES);

        assertProblem(response, 404, "MEDIA_NOT_FOUND");
    }

    @Test
    void update_ShouldReturn400_WhenIdIsNotAUuid() throws Exception {
        HttpResponse<String> response = put(MEDIA + "/not-a-uuid", NEW_VALUES);

        assertProblem(response, 400, "INVALID_UUID");
    }
}
