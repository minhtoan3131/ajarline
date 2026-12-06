package vn.io.ajarline.content.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static vn.io.ajarline.content.contract.PublicationStatus.PUBLISHED;
import static vn.io.ajarline.support.ContentTestData.insertArticle;
import static vn.io.ajarline.support.NewsTestData.insertNews;
import static vn.io.ajarline.support.TopicTestData.uuid;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;
import vn.io.ajarline.administration.api.AbstractAdminAuthenticationIT;
import vn.io.ajarline.media.contract.MediaLookup;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({PostgreSqlTestConfiguration.class, MediaStorageTestConfiguration.class,
        AbstractAdminAuthenticationIT.ProbeConfiguration.class})
class PublicBodyMediaApiIT extends AbstractAdminAuthenticationIT {

    @Autowired private JdbcTemplate jdbc;
    @MockitoSpyBean private MediaLookup mediaLookup;

    private UUID imageA;
    private UUID imageB;

    @BeforeEach
    void insertTwoImages() {
        cleanUp();
        Instant now = Instant.parse("2026-12-01T00:00:00Z");
        imageA = MediaAssetRows.insert(jdbc, MediaAssetRows.sha('a'), "OWN", now, null, null, null);
        imageB = MediaAssetRows.insert(jdbc, MediaAssetRows.sha('b'), "OWN", now, null, null, null);
    }

    @AfterEach
    void cleanUp() {
        LearningTestData.deleteAll(jdbc);
        jdbc.update("DELETE FROM media_deletion");
        jdbc.update("DELETE FROM media_asset");
    }

    @Test
    void get_ShouldReturnTheImagesOfTheBody_WhenAnArticleHasLibraryImages() throws Exception {
        insertArticle(jdbc, uuid(1), "an-article", "An Article", PUBLISHED);
        use(uuid(1), imageA, imageB);
        clearInvocations(mediaLookup);

        JsonNode body = JSON.readTree(new Browser().get("/api/v1/articles/an-article").body());

        assertMedia(body.get("media"), imageA, imageB);
        verifyOneLibraryQuery(imageA);
    }

    @Test
    void get_ShouldReturnTheImagesOfTheBody_WhenNewsHasLibraryImages() throws Exception {
        insertNews(jdbc, uuid(2), "a-news", PUBLISHED, "Summary", "# Body", "A source", "https://example.com/story");
        use(uuid(2), imageA);
        clearInvocations(mediaLookup);

        JsonNode body = JSON.readTree(new Browser().get("/api/v1/news/a-news").body());

        assertMedia(body.get("media"), imageA);
        verifyOneLibraryQuery(imageA);
    }

    @Test
    void get_ShouldReturnTheImagesOfTheOverview_WhenASeriesAndAModuleHaveLibraryImages() throws Exception {
        LearningTestData.insertPublicSeries(jdbc, 3000, "a-series", "A Series");
        use(uuid(3000), imageA);
        use(uuid(3001), imageB);
        clearInvocations(mediaLookup);

        JsonNode series = JSON.readTree(new Browser().get("/api/v1/series/a-series").body());
        verifyOneLibraryQuery(imageA);
        clearInvocations(mediaLookup);
        JsonNode module = JSON.readTree(new Browser().get("/api/v1/modules/a-series-module").body());
        verifyOneLibraryQuery(imageB);

        assertMedia(series.get("media"), imageA);
        assertMedia(module.get("media"), imageB);
    }

    @Test
    void get_ShouldReturnAnEmptyObject_WhenTheTextHasNoLibraryImage() throws Exception {
        insertNews(jdbc, uuid(2), "a-news", PUBLISHED, "Summary",
                "![old](https://example.com/old.png)", "A source", "https://example.com/story");

        JsonNode body = JSON.readTree(new Browser().get("/api/v1/news/a-news").body());

        assertThat(body.get("media").isObject()).isTrue();
        assertThat(body.get("media").size()).isZero();
    }

    @Test
    void get_ShouldGiveTheSameImagesToReadersAndToTheAdmin_WhenNewsHasLibraryImages() throws Exception {
        insertNews(jdbc, uuid(2), "a-news", PUBLISHED, "Summary", "# Body", "A source", "https://example.com/story");
        use(uuid(2), imageA, imageB);
        Browser admin = authenticatedBrowser();

        JsonNode publicBody = JSON.readTree(new Browser().get("/api/v1/news/a-news").body());
        JsonNode adminBody = JSON.readTree(admin.get("/api/admin/v1/news/" + uuid(2)).body());

        assertThat(adminBody.get("media")).isEqualTo(publicBody.get("media"));
    }

    private void use(UUID contentId, UUID... images) {
        for (UUID image : images) {
            jdbc.update("INSERT INTO media_usage (media_id, content_id) VALUES (?, ?)", image, contentId);
        }
    }

    private void assertMedia(JsonNode media, UUID... expected) {
        assertThat(media.propertyNames()).containsExactlyInAnyOrder(
                Arrays.stream(expected).map(UUID::toString).toArray(String[]::new));
        for (UUID id : expected) {
            JsonNode ref = media.get(id.toString());
            assertThat(ref.get("id").asString()).isEqualTo(id.toString());
            assertThat(ref.get("url").asString()).isNotBlank();
        }
    }

    private void verifyOneLibraryQuery(UUID anImageOfTheText) {
        verify(mediaLookup, times(1)).refsOf(
                argThat((Collection<UUID> ids) -> ids.contains(anImageOfTheText)));
    }
}
