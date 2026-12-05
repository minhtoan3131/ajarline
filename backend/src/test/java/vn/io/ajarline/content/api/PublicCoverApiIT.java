package vn.io.ajarline.content.api;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.io.ajarline.support.TopicTestData.uuid;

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
import vn.io.ajarline.administration.api.AbstractAdminAuthenticationIT;
import vn.io.ajarline.content.contract.PublicationStatus;
import vn.io.ajarline.support.ContentTestData;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.NewsTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({PostgreSqlTestConfiguration.class, MediaStorageTestConfiguration.class,
        AbstractAdminAuthenticationIT.ProbeConfiguration.class})
class PublicCoverApiIT extends AbstractAdminAuthenticationIT {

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
    void getNews_ShouldReturnTheCoverReference_WhenNewsHasACover() throws Exception {
        insertPublishedNews(1, "with-cover", imageId);

        JsonNode body = JSON.readTree(new Browser().get("/api/v1/news/with-cover").body());

        JsonNode cover = body.get("cover");
        assertThat(cover.get("id").asString()).isEqualTo(imageId.toString());
        assertThat(cover.get("url").asString()).startsWith("/media/");
        assertThat(cover.get("width").asInt()).isEqualTo(800);
        assertThat(cover.get("height").asInt()).isEqualTo(600);
        assertThat(cover.has("alt")).isFalse();
        assertThat(body.has("coverMediaId")).isFalse();
    }

    @Test
    void getNews_ShouldReturnNullCover_WhenNewsHasNoCover() throws Exception {
        insertPublishedNews(1, "no-cover", null);

        JsonNode body = JSON.readTree(new Browser().get("/api/v1/news/no-cover").body());

        assertThat(body.has("cover")).isTrue();
        assertThat(body.get("cover").isNull()).isTrue();
    }

    @Test
    void listNews_ShouldReturnEachCover_WhenSomeItemsHaveCovers() throws Exception {
        insertPublishedNews(1, "with-cover", imageId);
        insertPublishedNews(2, "no-cover", null);

        JsonNode items = JSON.readTree(new Browser().get("/api/v1/news").body()).get("items");

        assertThat(items).hasSize(2);
        for (JsonNode item : items) {
            assertThat(item.has("cover")).isTrue();
            boolean hasCover = "with-cover".equals(item.get("slug").asString());
            assertThat(item.get("cover").isNull()).isEqualTo(!hasCover);
        }
    }

    @Test
    void getAndListSeries_ShouldReturnTheCover_WhenSeriesHasACover() throws Exception {
        LearningTestData.insertPublicSeries(jdbc, 3000, "series-a", "Series A");
        jdbc.update("UPDATE content_item SET cover_media_id = ? WHERE id = ?", imageId, uuid(3000));
        Browser browser = new Browser();

        JsonNode detail = JSON.readTree(browser.get("/api/v1/series/series-a").body());
        JsonNode item = JSON.readTree(browser.get("/api/v1/series").body()).get("items").get(0);

        assertThat(detail.get("cover").get("id").asString()).isEqualTo(imageId.toString());
        assertThat(item.get("cover").get("id").asString()).isEqualTo(imageId.toString());
        assertThat(detail.get("modules").get(0).has("cover")).isFalse();
    }

    @Test
    void getArticle_ShouldHaveNoCoverKey_WhenTheArticleRowHasACoverColumn() throws Exception {
        UUID articleId = uuid(60);
        ContentTestData.insertArticle(jdbc, articleId, "an-article", "An article", PublicationStatus.PUBLISHED);
        jdbc.update("UPDATE content_item SET cover_media_id = ? WHERE id = ?", imageId, articleId);

        HttpResponse<String> response = new Browser().get("/api/v1/articles/an-article");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(response.body()).has("cover")).isFalse();
    }

    private void insertPublishedNews(int number, String slug, UUID coverId) {
        UUID id = uuid(number);
        NewsTestData.insertNews(jdbc, id, slug, PublicationStatus.PUBLISHED,
                "A summary", "# A body", "A source", "https://example.com/story");
        jdbc.update("UPDATE content_item SET cover_media_id = ? WHERE id = ?", coverId, id);
    }
}
