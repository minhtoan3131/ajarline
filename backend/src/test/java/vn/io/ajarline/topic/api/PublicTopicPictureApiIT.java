package vn.io.ajarline.topic.api;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.io.ajarline.support.TopicTestData.insertAssignment;
import static vn.io.ajarline.support.TopicTestData.insertTopic;
import static vn.io.ajarline.support.TopicTestData.uuid;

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
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.NewsTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({PostgreSqlTestConfiguration.class, MediaStorageTestConfiguration.class,
        AbstractAdminAuthenticationIT.ProbeConfiguration.class})
class PublicTopicPictureApiIT extends AbstractAdminAuthenticationIT {

    private static final UUID NEWS_ID = uuid(1);
    private static final UUID WITH_PICTURE = uuid(11);
    private static final UUID WITHOUT_PICTURE = uuid(12);

    @Autowired
    private JdbcTemplate jdbc;

    private UUID imageId;

    @BeforeEach
    void insertTopicsAndOnePublicNewsItem() {
        cleanUp();
        imageId = MediaAssetRows.insert(
                jdbc, MediaAssetRows.sha('a'), "OWN", Instant.parse("2026-12-01T00:00:00Z"), null, null, null);
        insertTopic(jdbc, WITH_PICTURE, "java", "Java", true);
        insertTopic(jdbc, WITHOUT_PICTURE, "go", "Go", true);
        jdbc.update("UPDATE topic SET picture_media_id = ? WHERE id = ?", imageId, WITH_PICTURE);
        NewsTestData.insertNews(jdbc, NEWS_ID, "a-news", PublicationStatus.PUBLISHED,
                "A summary", "# A body", "A source", "https://example.com/story");
        insertAssignment(jdbc, NEWS_ID, WITH_PICTURE);
        insertAssignment(jdbc, NEWS_ID, WITHOUT_PICTURE);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM content_item");
        jdbc.update("DELETE FROM topic");
        jdbc.update("DELETE FROM media_deletion");
        jdbc.update("DELETE FROM media_asset");
    }

    @Test
    void list_ShouldReturnThePicture_WhenATopicHasOne() throws Exception {
        JsonNode topics = JSON.readTree(new Browser().get("/api/v1/topics").body()).get("topics");

        assertThat(topics).hasSize(2);
        assertThat(topics.get(0).get("slug").asString()).isEqualTo("go");
        assertThat(topics.get(0).get("picture").isNull()).isTrue();
        assertThat(topics.get(1).get("picture").get("id").asString()).isEqualTo(imageId.toString());
        assertThat(topics.get(1).get("picture").has("alt")).isFalse();
    }

    @Test
    void get_ShouldReturnThePicture_WhenTheTopicHasOne() throws Exception {
        JsonNode body = JSON.readTree(new Browser().get("/api/v1/topics/java").body());

        assertThat(body.get("picture").get("id").asString()).isEqualTo(imageId.toString());
        assertThat(body.has("pictureMediaId")).isFalse();
    }

    @Test
    void listTopicContent_ShouldReturnNewsCoverAndTopicPictures() throws Exception {
        jdbc.update("UPDATE content_item SET cover_media_id = ? WHERE id = ?", imageId, NEWS_ID);
        JsonNode items = JSON.readTree(new Browser().get("/api/v1/topics/java/content").body()).get("items");
        assertThat(items).hasSize(1);
        assertThat(items.get(0).get("cover").get("id").asString()).isEqualTo(imageId.toString());
        assertThat(items.get(0).get("topics").get(0).has("picture")).isTrue();
    }

    @Test
    void getNews_ShouldReturnThePictureOfEveryEmbeddedTopic() throws Exception {
        JsonNode topics = JSON.readTree(new Browser().get("/api/v1/news/a-news").body()).get("topics");

        assertThat(topics).hasSize(2);
        for (JsonNode topic : topics) {
            assertThat(topic.has("picture")).isTrue();
            boolean hasPicture = "java".equals(topic.get("slug").asString());
            assertThat(topic.get("picture").isNull()).isEqualTo(!hasPicture);
        }
    }
}
