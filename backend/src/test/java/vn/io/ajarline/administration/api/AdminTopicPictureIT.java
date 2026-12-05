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
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.TopicTestData;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({PostgreSqlTestConfiguration.class, MediaStorageTestConfiguration.class,
        AbstractAdminAuthenticationIT.ProbeConfiguration.class})
class AdminTopicPictureIT extends AbstractAdminAuthenticationIT {

    private static final String TOPICS = "/api/admin/v1/topics";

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
        jdbc.update("DELETE FROM content_item");
        jdbc.update("DELETE FROM topic");
        jdbc.update("DELETE FROM media_deletion");
        jdbc.update("DELETE FROM media_asset");
    }

    @Test
    void create_ShouldReturnThePicture_WhenTheImageExists() throws Exception {
        Browser browser = authenticatedBrowser();

        HttpResponse<String> response = browser.post(
                TOPICS, payload("java", "Java", imageId.toString()), csrf(browser));

        assertThat(response.statusCode()).isEqualTo(201);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("pictureMediaId").asString()).isEqualTo(imageId.toString());
        assertThat(body.get("picture").get("id").asString()).isEqualTo(imageId.toString());
        assertThat(body.get("picture").get("url").asString()).startsWith("/media/");
        assertThat(body.get("picture").has("alt")).isFalse();
    }

    @Test
    void create_ShouldReturn422WithFieldError_WhenTheImageIsNotInTheLibrary() throws Exception {
        Browser browser = authenticatedBrowser();

        HttpResponse<String> response = browser.post(
                TOPICS, payload("java", "Java", UUID.randomUUID().toString()), csrf(browser));

        assertPictureNotFound(response);
        JsonNode error = JSON.readTree(response.body()).get("errors").get(0);
        assertThat(error.get("field").asString()).isEqualTo("pictureMediaId");
        assertThat(error.get("code").asString()).isEqualTo("MEDIA_NOT_FOUND");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM topic", Long.class)).isZero();
    }

    @Test
    void update_ShouldReturn422AndKeepTheTopic_WhenTheImageIsNotInTheLibrary() throws Exception {
        Browser browser = authenticatedBrowser();
        String token = csrf(browser);
        String id = createTopic(browser, token, null);

        HttpResponse<String> response = browser.put(
                TOPICS + "/" + id, editPayload("Java platform", UUID.randomUUID().toString()), token, null);

        assertPictureNotFound(response);
        assertThat(jdbc.queryForObject(
                "SELECT name FROM topic WHERE id = ?::uuid", String.class, id)).isEqualTo("Java");
    }

    @Test
    void update_ShouldNotChangeRevisionOfContent_WhenOnlyThePictureChanges() throws Exception {
        UUID topicId = TopicTestData.uuid(1);
        UUID contentId = TopicTestData.uuid(2);
        TopicTestData.insertTopic(jdbc, topicId, "java", "Java", true);
        TopicTestData.insertContentItem(jdbc, contentId, "an-article");
        TopicTestData.insertAssignment(jdbc, contentId, topicId);
        Browser browser = authenticatedBrowser();
        String token = csrf(browser);

        HttpResponse<String> response = browser.put(
                TOPICS + "/" + topicId, editPayload("Java", imageId.toString()), token, null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(revisionOf(contentId)).isEqualTo(1);

        browser.put(TOPICS + "/" + topicId, editPayload("Java platform", imageId.toString()), token, null);

        assertThat(revisionOf(contentId)).isEqualTo(2);
    }

    @Test
    void list_ShouldReturnEachPicture_WhenTopicsHaveImages() throws Exception {
        Browser browser = authenticatedBrowser();
        String token = csrf(browser);
        createTopic(browser, token, imageId.toString());
        browser.post(TOPICS, payload("go", "Go", null), token);

        JsonNode topics = JSON.readTree(browser.get(TOPICS).body()).get("topics");

        assertThat(topics).hasSize(2);
        assertThat(topics.get(0).get("name").asString()).isEqualTo("Go");
        assertThat(topics.get(0).get("picture").isNull()).isTrue();
        assertThat(topics.get(1).get("picture").get("id").asString()).isEqualTo(imageId.toString());
    }

    @Test
    void update_ShouldReturn400_WhenPictureKeyIsMissingOrNotAUuid() throws Exception {
        Browser browser = authenticatedBrowser();
        String token = csrf(browser);
        String id = createTopic(browser, token, null);
        ObjectNode missing = editNode("Java", null);
        missing.remove("pictureMediaId");

        assertProblem(browser.put(
                TOPICS + "/" + id, JSON.writeValueAsString(missing), token, null), 400, "INVALID_REQUEST");
        assertProblem(browser.put(
                TOPICS + "/" + id, editPayload("Java", "not-a-uuid"), token, null), 400, "INVALID_UUID");
    }

    private String createTopic(Browser browser, String token, String pictureId) throws Exception {
        HttpResponse<String> response = browser.post(TOPICS, payload("java", "Java", pictureId), token);
        assertThat(response.statusCode()).isEqualTo(201);
        return JSON.readTree(response.body()).get("id").asString();
    }

    private long revisionOf(UUID contentId) {
        return jdbc.queryForObject("SELECT revision FROM content_item WHERE id = ?", Long.class, contentId);
    }

    private void assertPictureNotFound(HttpResponse<String> response) throws Exception {
        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/problem+json");
        assertNoStore(response);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("code").asString()).isEqualTo("VALIDATION_FAILED");
        assertThat(body.get("errors")).hasSize(1);
        assertThat(body.get("errors").get(0).get("field").asString()).isEqualTo("pictureMediaId");
        assertThat(body.get("errors").get(0).get("code").asString()).isEqualTo("MEDIA_NOT_FOUND");
    }

    private String payload(String slug, String name, String pictureId) throws Exception {
        ObjectNode body = editNode(name, pictureId);
        body.put("slug", slug);
        return JSON.writeValueAsString(body);
    }

    private String editPayload(String name, String pictureId) throws Exception {
        return JSON.writeValueAsString(editNode(name, pictureId));
    }

    private ObjectNode editNode(String name, String pictureId) {
        ObjectNode body = JSON.createObjectNode();
        body.put("name", name);
        body.putNull("description");
        body.put("active", true);
        if (pictureId == null) {
            body.putNull("pictureMediaId");
        } else {
            body.put("pictureMediaId", pictureId);
        }
        return body;
    }
}
