package vn.io.ajarline.administration.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import vn.io.ajarline.media.contract.MediaUsage;
import vn.io.ajarline.media.contract.MediaUsageKind;
import vn.io.ajarline.media.contract.MediaUsageSource;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({PostgreSqlTestConfiguration.class, MediaStorageTestConfiguration.class,
        AbstractAdminAuthenticationIT.ProbeConfiguration.class, AdminMediaDeleteIT.UsageConfiguration.class})
class AdminMediaDeleteIT extends AbstractAdminAuthenticationIT {

    private static final String MEDIA = "/api/admin/v1/media";
    private static final String SHA = MediaAssetRows.sha('a');

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StubMediaUsageSource usageSource;

    private UUID id;

    @BeforeEach
    void clearTablesAndInsertOneImage() {
        usageSource.usages.clear();
        jdbcTemplate.update("DELETE FROM media_deletion");
        jdbcTemplate.update("DELETE FROM media_asset");
        id = MediaAssetRows.insert(jdbcTemplate, SHA, "OWN", Instant.parse("2026-12-01T00:00:00Z"), null, null, null);
    }

    private HttpResponse<String> delete(String path) throws Exception {
        Browser browser = authenticatedBrowser();
        return browser.send("DELETE", path, null, csrf(browser), null);
    }

    private int count(String table) {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }

    @Test
    void delete_ShouldRemoveRowWriteMarkAndKeepFiles_WhenImageIsNotUsed() throws Exception {
        Path file = MediaStorageTestConfiguration.storageRoot().resolve("public/aa/" + SHA + "-w480.webp");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "file");

        HttpResponse<String> response = delete(MEDIA + "/" + id);

        assertThat(response.statusCode()).isEqualTo(204);
        assertNoStore(response);
        assertThat(response.body()).isEmpty();
        assertThat(count("media_asset")).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM media_deletion WHERE sha256 = ? AND deleted_at IS NOT NULL",
                Integer.class, SHA)).isEqualTo(1);
        assertThat(file).exists();
    }

    @Test
    void delete_ShouldReturn404_WhenImageWasAlreadyDeleted() throws Exception {
        Browser browser = authenticatedBrowser();
        String token = csrf(browser);
        assertThat(browser.send("DELETE", MEDIA + "/" + id, null, token, null).statusCode()).isEqualTo(204);

        HttpResponse<String> again = browser.send("DELETE", MEDIA + "/" + id, null, token, null);

        assertProblem(again, 404, "MEDIA_NOT_FOUND");
    }

    @Test
    void delete_ShouldReturn409AndKeepEverything_WhenAUsageSourceReportsUse() throws Exception {
        UUID contentId = UUID.randomUUID();
        usageSource.usages.put(id, List.of(new MediaUsage(MediaUsageKind.COVER, contentId, null, "A cover")));

        HttpResponse<String> response = delete(MEDIA + "/" + id);

        assertProblem(response, 409, "MEDIA_IN_USE");
        assertThat(count("media_asset")).isEqualTo(1);
        assertThat(count("media_deletion")).isZero();

        Browser browser = authenticatedBrowser();
        JsonNode detail = JSON.readTree(browser.get(MEDIA + "/" + id).body());
        JsonNode usage = detail.get("usages").get(0);
        assertThat(usage.propertyNames()).containsExactlyInAnyOrder("kind", "contentId", "topicId", "title");
        assertThat(usage.get("kind").asString()).isEqualTo("COVER");
        assertThat(usage.get("contentId").asString()).isEqualTo(contentId.toString());
        assertThat(usage.get("topicId").isNull()).isTrue();
        assertThat(usage.get("title").asString()).isEqualTo("A cover");
    }

    @Test
    void delete_ShouldReturn400_WhenBodyIsNotEmpty() throws Exception {
        Browser browser = authenticatedBrowser();

        HttpResponse<String> response = browser.send(
                "DELETE", MEDIA + "/" + id, "{}", csrf(browser), "application/json");

        assertProblem(response, 400, "INVALID_REQUEST");
        assertThat(count("media_asset")).isEqualTo(1);
    }

    @Test
    void delete_ShouldReturn400_WhenIdIsNotAUuid() throws Exception {
        assertProblem(delete(MEDIA + "/not-a-uuid"), 400, "INVALID_UUID");
    }

    @Test
    void delete_ShouldKeepRow_WhenTheDeletionMarkCannotBeWritten() throws Exception {
        jdbcTemplate.execute("""
                CREATE FUNCTION fail_media_deletion() RETURNS trigger AS $$
                BEGIN
                    RAISE EXCEPTION 'media_deletion is blocked by the test';
                END;
                $$ LANGUAGE plpgsql
                """);
        jdbcTemplate.execute("""
                CREATE TRIGGER trg_fail_media_deletion BEFORE INSERT ON media_deletion
                FOR EACH ROW EXECUTE FUNCTION fail_media_deletion()
                """);
        try {
            HttpResponse<String> response = delete(MEDIA + "/" + id);

            assertProblem(response, 500, "INTERNAL_ERROR");
            assertThat(count("media_asset")).isEqualTo(1);
            assertThat(count("media_deletion")).isZero();
        } finally {
            jdbcTemplate.execute("DROP TRIGGER trg_fail_media_deletion ON media_deletion");
            jdbcTemplate.execute("DROP FUNCTION fail_media_deletion()");
        }
    }

    static class StubMediaUsageSource implements MediaUsageSource {
        private final Map<UUID, List<MediaUsage>> usages = new ConcurrentHashMap<>();

        @Override
        public Map<UUID, List<MediaUsage>> usagesOf(Collection<UUID> mediaIds) {
            Map<UUID, List<MediaUsage>> found = new HashMap<>();
            for (UUID id : mediaIds) {
                if (usages.containsKey(id)) {
                    found.put(id, usages.get(id));
                }
            }
            return found;
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class UsageConfiguration {

        @Bean
        StubMediaUsageSource stubMediaUsageSource() {
            return new StubMediaUsageSource();
        }
    }
}
