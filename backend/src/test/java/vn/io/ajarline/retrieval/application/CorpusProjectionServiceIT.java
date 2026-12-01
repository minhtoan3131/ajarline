package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.content.contract.ArticleContentInput;
import vn.io.ajarline.content.contract.ArticleCreator;
import vn.io.ajarline.publication.contract.ContentPublisher;
import vn.io.ajarline.publication.contract.ContentUnpublisher;
import vn.io.ajarline.retrieval.contract.CorpusProjection;
import vn.io.ajarline.retrieval.contract.ProjectionOutcome;
import vn.io.ajarline.retrieval.contract.ProjectionTimeoutException;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.FakeEmbeddingService;
import vn.io.ajarline.support.FakeEmbeddingTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "ajarline.projection.worker.enabled=true",
        "ajarline.projection.worker.delay=100ms"
})
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class,
        FakeEmbeddingTestConfiguration.class})
class CorpusProjectionServiceIT {

    private static final Duration LONG_ENOUGH = Duration.ofSeconds(30);
    private static final OffsetDateTime NEVER_DUE = OffsetDateTime.parse("2100-01-01T00:00:00Z");

    @Autowired private CorpusProjection corpus;
    @Autowired private ArticleCreator articleCreator;
    @Autowired private ContentPublisher publisher;
    @Autowired private ContentUnpublisher unpublisher;
    @Autowired private FakeEmbeddingService embeddings;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void resetDatabase() {
        deleteRows();
        embeddings.reset();
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    void projectAndAwait_ShouldReturnTheState_WhenEveryJobEnds() {
        UUID first = publishedArticle("first");
        UUID second = publishedArticle("second");
        createDraft("a-draft");

        ProjectionOutcome outcome = corpus.projectAndAwait(LONG_ENOUGH);

        assertThat(outcome.publicIds()).containsExactlyInAnyOrder(first, second);
        assertThat(outcome.entityCount()).isEqualTo(2);
        assertThat(outcome.semanticReadyCount()).isEqualTo(2);
        assertThat(outcome.jobsByState()).doesNotContainKeys("PENDING", "RUNNING", "FAILED");
    }

    @Test
    void projectAndAwait_ShouldNotCountHiddenItems_WhenAnItemWasUnpublished() {
        UUID shown = publishedArticle("shown");
        UUID hidden = publishedArticle("hidden");
        corpus.projectAndAwait(LONG_ENOUGH);
        unpublisher.unpublish(hidden, 2);

        ProjectionOutcome outcome = corpus.projectAndAwait(LONG_ENOUGH);

        assertThat(outcome.publicIds()).containsExactly(shown);
        assertThat(outcome.entityCount()).isEqualTo(1);
        assertThat(count("retrieval_entity")).isEqualTo(2);
    }

    @Test
    void projectAndAwait_ShouldReportTheFailedJob_WhenAJobFailed() {
        UUID id = publishedArticle("an-article");
        insertJob(id, "FAILED");

        ProjectionOutcome outcome = corpus.projectAndAwait(LONG_ENOUGH);

        assertThat(outcome.jobsByState()).containsEntry("FAILED", 1L);
    }

    @Test
    void projectAndAwait_ShouldThrowWithTheCounts_WhenAJobStaysOpen() {
        UUID id = publishedArticle("an-article");
        insertJob(id, "PENDING");

        assertThatThrownBy(() -> corpus.projectAndAwait(Duration.ofSeconds(1)))
                .isInstanceOfSatisfying(ProjectionTimeoutException.class,
                        timeout -> assertThat(timeout.jobsByState())
                                .containsEntry("PENDING", 1L));
    }

    @Test
    void projectAndAwait_ShouldNotCountTheJobsOfAnotherRevision_WhenTheyFailedOrWereCancelled() {
        UUID id = publishedArticle("an-article");
        long other = currentRevision(id) + 1;
        insertJob(id, other, "FAILED");
        insertJob(id, other, "CANCELLED_STALE");

        ProjectionOutcome outcome = corpus.projectAndAwait(LONG_ENOUGH);

        assertThat(outcome.jobsByState()).doesNotContainKeys("FAILED", "CANCELLED_STALE");
        assertThat(outcome.entityCount()).isEqualTo(1);
    }

    @Test
    void projectAndAwait_ShouldNotWaitForAJobOfAnotherRevision_WhenItIsStillPending() {
        UUID id = publishedArticle("an-article");
        insertJob(id, currentRevision(id) + 1, "PENDING");

        ProjectionOutcome outcome = corpus.projectAndAwait(LONG_ENOUGH);

        assertThat(outcome.entityCount()).isEqualTo(1);
        assertThat(outcome.jobsByState()).doesNotContainKey("PENDING");
    }

    @Test
    void projectAndAwait_ShouldReject_WhenTheTimeoutIsNotPositive() {
        assertThatThrownBy(() -> corpus.projectAndAwait(Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private UUID publishedArticle(String slug) {
        UUID id = createDraft(slug);
        publisher.publish(id, 1);
        return id;
    }

    private UUID createDraft(String slug) {
        return articleCreator.create(new ArticleContentInput(
                "Title " + slug, slug, "A summary", "A body", List.of())).id();
    }

    private void insertJob(UUID contentId, String state) {
        insertJob(contentId, currentRevision(contentId), state);
    }

    // A job that is due in the year 2100 is never taken by the worker.
    private void insertJob(UUID contentId, long revision, String state) {
        jdbc.update("""
                INSERT INTO retrieval_projection_job
                    (id, content_id, target_revision, state, attempt_count,
                     available_at, created_at)
                VALUES (?, ?, ?, ?, 0, ?, now())
                """, UUID.randomUUID(), contentId, revision, state, NEVER_DUE);
    }

    private long currentRevision(UUID contentId) {
        return jdbc.queryForObject(
                "SELECT revision FROM content_item WHERE id = ?", Long.class, contentId);
    }

    private long count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class);
    }
}
