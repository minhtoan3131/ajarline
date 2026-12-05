package vn.io.ajarline.retrieval.application;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.content.contract.ArticleContentInput;
import vn.io.ajarline.content.contract.ArticleCreator;
import vn.io.ajarline.content.contract.ArticleEditor;
import vn.io.ajarline.content.contract.ContentRecordInput;
import vn.io.ajarline.content.contract.NewsContentInput;
import vn.io.ajarline.content.contract.NewsEditor;
import vn.io.ajarline.content.contract.NewsSource;
import vn.io.ajarline.content.contract.ProjectionRequestPort;
import vn.io.ajarline.content.contract.PublicationStatus;
import vn.io.ajarline.learning.contract.SeriesContentInput;
import vn.io.ajarline.learning.contract.SeriesCreator;
import vn.io.ajarline.publication.contract.ContentPublisher;
import vn.io.ajarline.publication.contract.ContentUnpublisher;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.ContentTestData;
import vn.io.ajarline.support.NewsTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.TopicTestData;
import vn.io.ajarline.topic.contract.TopicEditor;
import vn.io.ajarline.topic.contract.TopicUpdateInput;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static vn.io.ajarline.support.TopicTestData.uuid;

@SpringBootTest
@Import({
        PostgreSqlTestConfiguration.class,
        ContentApplicationTestConfiguration.class,
        ProjectionRequestRollbackIT.StubProjectionRequestConfiguration.class
})
class ProjectionRequestRollbackIT {

    // The message names the slug constraint on purpose. If the call moved into the slug
    // error handling, the failure would turn into a slug conflict and these tests would fail.
    private static final String PORT_FAILURE = "Simulated failure: uk_content_item_type_slug";

    private static final UUID CONTENT_ID = uuid(1);
    private static final UUID TOPIC_ID = uuid(2);

    @TestConfiguration(proxyBeanMethods = false)
    static class StubProjectionRequestConfiguration {

        @Bean
        @Primary
        ProjectionRequestPort stubProjectionRequestPort() {
            return targets -> {
                throw new DataIntegrityViolationException(PORT_FAILURE);
            };
        }
    }

    @Autowired private SeriesCreator seriesCreator;
    @Autowired private ArticleCreator articleCreator;
    @Autowired private ArticleEditor articleEditor;
    @Autowired private NewsEditor newsEditor;
    @Autowired private ContentPublisher publisher;
    @Autowired private ContentUnpublisher unpublisher;
    @Autowired private TopicEditor topicEditor;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void resetDatabase() {
        deleteRows();
    }

    @AfterEach
    void deleteRows() {
        jdbc.update("DELETE FROM content_item");
        jdbc.update("DELETE FROM topic");
    }

    @Test
    void createSeries_ShouldSaveNothing_WhenProjectionRequestFails() {
        SeriesContentInput input = new SeriesContentInput(
                new ContentRecordInput("A series", "a-series", "Summary", List.of(), vn.io.ajarline.content.contract.CoverSelection.keep()), "# Overview");

        assertPortFailure(() -> seriesCreator.create(input));

        assertThat(contentCount()).isZero();
    }

    @Test
    void createArticle_ShouldSaveNothing_WhenProjectionRequestFails() {
        ArticleContentInput input = new ArticleContentInput(
                "An article", "an-article", "Summary", "# Body");

        assertPortFailure(() -> articleCreator.create(input));

        assertThat(contentCount()).isZero();
    }

    @Test
    void replaceArticle_ShouldKeepOldState_WhenProjectionRequestFails() {
        insertArticle(PublicationStatus.DRAFT);
        ArticleContentInput input = new ArticleContentInput(
                "New title", "an-article", "Summary", "# New body");

        assertPortFailure(() -> articleEditor.replace(CONTENT_ID, 1, input));

        assertUnchanged("An article", "DRAFT");
        assertThat(jdbc.queryForObject(
                "SELECT body_markdown FROM article WHERE content_id = ?",
                String.class, CONTENT_ID)).isEqualTo("# Fixture body");
    }

    @Test
    void replaceNews_ShouldKeepOldState_WhenProjectionRequestFails() {
        NewsTestData.insertCompleteDraft(jdbc, CONTENT_ID, "a-news");
        NewsContentInput input = new NewsContentInput(
                new ContentRecordInput("New title", "a-news", "Summary", List.of(), vn.io.ajarline.content.contract.CoverSelection.keep()),
                "# New body",
                new NewsSource("A source", "https://example.com/story", null));

        assertPortFailure(() -> newsEditor.replace(CONTENT_ID, 1, input));

        assertUnchanged("News a-news", "DRAFT");
    }

    @Test
    void publish_ShouldKeepDraft_WhenProjectionRequestFails() {
        insertArticle(PublicationStatus.DRAFT);

        assertPortFailure(() -> publisher.publish(CONTENT_ID, 1));

        assertUnchanged("An article", "DRAFT");
    }

    @Test
    void unpublish_ShouldKeepPublished_WhenProjectionRequestFails() {
        insertArticle(PublicationStatus.PUBLISHED);

        assertPortFailure(() -> unpublisher.unpublish(CONTENT_ID, 1));

        assertUnchanged("An article", "PUBLISHED");
    }

    @Test
    void renameTopic_ShouldKeepNameAndRevision_WhenProjectionRequestFails() {
        insertArticle(PublicationStatus.DRAFT);
        TopicTestData.insertTopic(jdbc, TOPIC_ID, "java", "Java", true);
        TopicTestData.insertAssignment(jdbc, CONTENT_ID, TOPIC_ID);

        assertPortFailure(() -> topicEditor.replace(
                TOPIC_ID, new TopicUpdateInput("New name", null, true, null)));

        assertUnchanged("An article", "DRAFT");
        assertThat(jdbc.queryForObject(
                "SELECT name FROM topic WHERE id = ?", String.class, TOPIC_ID)).isEqualTo("Java");
    }

    private void insertArticle(PublicationStatus status) {
        ContentTestData.insertArticle(jdbc, CONTENT_ID, "an-article", "An article", status);
    }

    private void assertPortFailure(ThrowingCallable change) {
        assertThatThrownBy(change)
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessage(PORT_FAILURE);
    }

    private void assertUnchanged(String title, String status) {
        assertThat(jdbc.queryForMap(
                "SELECT title, status, revision FROM content_item WHERE id = ?", CONTENT_ID))
                .containsEntry("title", title)
                .containsEntry("status", status)
                .containsEntry("revision", 1L);
    }

    private long contentCount() {
        return jdbc.queryForObject("SELECT count(*) FROM content_item", Long.class);
    }
}
