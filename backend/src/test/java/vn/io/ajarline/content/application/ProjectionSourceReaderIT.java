package vn.io.ajarline.content.application;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.ProjectionSource;
import vn.io.ajarline.content.contract.ProjectionSourceReader;
import vn.io.ajarline.content.contract.PublicationStatus;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.NewsTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.TopicTestData;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class})
class ProjectionSourceReaderIT {

    private static final UUID NEWS_ID = TopicTestData.uuid(3001);

    @Autowired private ProjectionSourceReader reader;
    @Autowired private TransactionTemplate transaction;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void resetDatabase() {
        deleteRows();
        LearningTestData.insertStandardScenarios(jdbc);
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
        jdbc.update("DELETE FROM topic");
    }

    @Test
    void sourceOf_ShouldReturnOwnDataOnly_WhenArticleIsInModule() {
        UUID zeta = TopicTestData.uuid(1);
        UUID alpha = TopicTestData.uuid(2);
        TopicTestData.insertTopic(jdbc, zeta, "zeta", "Zeta", true);
        // An inactive Topic stays on the content, so it must be returned too.
        TopicTestData.insertTopic(jdbc, alpha, "alpha", "Alpha", false);
        TopicTestData.insertAssignment(jdbc, LearningTestData.ARTICLE_A1, zeta);
        TopicTestData.insertAssignment(jdbc, LearningTestData.ARTICLE_A1, alpha);

        ProjectionSource source = sourceOf(LearningTestData.ARTICLE_A1);

        assertThat(source).isEqualTo(new ProjectionSource(
                LearningTestData.ARTICLE_A1, ContentType.ARTICLE, "Article article-a1",
                "Fixture summary", List.of("Alpha", "Zeta"), "# Fixture body",
                null, null, Instant.parse("2026-11-12T00:00:00Z")));
    }

    @Test
    void sourceOf_ShouldReturnBodyAndSource_WhenContentIsNews() {
        NewsTestData.insertCompleteDraft(jdbc, NEWS_ID, "a-news");
        jdbc.update("UPDATE news SET source_published_at = ? WHERE content_id = ?",
                OffsetDateTime.parse("2026-11-01T08:00:00Z"), NEWS_ID);

        ProjectionSource source = sourceOf(NEWS_ID);

        assertThat(source).isEqualTo(new ProjectionSource(
                NEWS_ID, ContentType.NEWS, "News a-news", "Fixture summary", List.of(),
                "# Fixture body", "Fixture source",
                Instant.parse("2026-11-01T08:00:00Z"), null));
    }

    @Test
    void sourceOf_ShouldReturnNoBody_WhenContentIsSeries() {
        ProjectionSource source = sourceOf(LearningTestData.SERIES_A);

        assertThat(source).isEqualTo(new ProjectionSource(
                LearningTestData.SERIES_A, ContentType.SERIES, "Fixture series-a",
                "Fixture summary", List.of(), null,
                null, null, Instant.parse("2026-11-18T00:00:00Z")));
    }

    @Test
    void revisionOf_ShouldReturnStoredRevision_WhenContentExists() {
        jdbc.update("UPDATE content_item SET revision = 7 WHERE id = ?",
                LearningTestData.ARTICLE_A1);

        assertThat(inTransaction(() -> reader.revisionOf(LearningTestData.ARTICLE_A1)))
                .hasValue(7);
        assertThat(inTransaction(() -> reader.lockRevisionOf(LearningTestData.ARTICLE_A1)))
                .hasValue(7);
    }

    @Test
    void sourceOf_ShouldReturnEmpty_WhenContentDoesNotExist() {
        UUID unknown = TopicTestData.uuid(9999);

        assertThat(inTransaction(() -> reader.revisionOf(unknown))).isEmpty();
        assertThat(inTransaction(() -> reader.lockRevisionOf(unknown))).isEmpty();
        assertThat(inTransaction(() -> reader.sourceOf(unknown))).isEmpty();
    }

    @Test
    void sourceOf_ShouldFail_WhenArticleHasNoSubtypeRow() {
        UUID id = TopicTestData.uuid(4001);
        LearningTestData.insertContentItem(jdbc, id, "ARTICLE", "broken", PublicationStatus.DRAFT);

        assertThatThrownBy(() -> sourceOf(id)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void revisionOf_ShouldFail_WhenCalledOutsideTransaction() {
        assertThatThrownBy(() -> reader.revisionOf(LearningTestData.ARTICLE_A1))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    private ProjectionSource sourceOf(UUID contentId) {
        return inTransaction(() -> reader.sourceOf(contentId)).orElseThrow();
    }

    private <T> T inTransaction(Supplier<T> work) {
        return transaction.execute(status -> work.get());
    }
}
