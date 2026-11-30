package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.io.ajarline.content.contract.ArticleContentInput;
import vn.io.ajarline.content.contract.ArticleCreator;
import vn.io.ajarline.content.contract.ArticleEditor;
import vn.io.ajarline.content.contract.PublicationStatus;
import vn.io.ajarline.publication.contract.ContentPublisher;
import vn.io.ajarline.retrieval.projection.LexicalDocumentBuilder;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.FakeEmbeddingService;
import vn.io.ajarline.support.FakeEmbeddingTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MutableClock;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.ProjectionTestData;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class,
        FakeEmbeddingTestConfiguration.class})
class ProjectionWorkerIT {

    private static final Instant NOW = Instant.parse("2026-11-29T00:00:00Z");

    @Autowired private ProjectionWorker worker;
    @Autowired private ArticleCreator articleCreator;
    @Autowired private ArticleEditor articleEditor;
    @Autowired private ContentPublisher publisher;
    @Autowired private MutableClock clock;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private FakeEmbeddingService embeddings;

    @MockitoSpyBean private LexicalDocumentBuilder builder;

    @BeforeEach
    void resetDatabaseAndClock() {
        deleteRows();
        clock.set(NOW);
        embeddings.reset();
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    void runOnce_ShouldIndexCurrentRevision_WhenContentChangedSeveralTimes() {
        UUID id = createArticle("an-article", "Old body");
        publisher.publish(id, 1);
        articleEditor.replace(id, 2, article("an-article", "New body"));

        worker.runOnce();
        worker.runOnce();
        worker.runOnce();

        assertThat(jdbc.queryForObject(
                "SELECT source_revision FROM retrieval_entity WHERE content_id = ?",
                Long.class, id)).isEqualTo(3);
        assertThat(jdbc.queryForObject(
                "SELECT lexical_text_d FROM retrieval_entity WHERE content_id = ?",
                String.class, id)).isEqualTo("New body");
        assertThat(countJobs("COMPLETED")).isEqualTo(1);
        assertThat(countJobs("CANCELLED_STALE")).isEqualTo(2);
    }

    @Test
    void runOnce_ShouldBuildOutsideTransaction_WhenItHandlesJob() {
        createArticle("an-article", "A body");
        AtomicBoolean builtInTransaction = new AtomicBoolean(true);
        doAnswer(invocation -> {
            builtInTransaction.set(TransactionSynchronizationManager.isActualTransactionActive());
            return invocation.callRealMethod();
        }).when(builder).build(any(), any());

        worker.runOnce();

        assertThat(builtInTransaction).isFalse();
        assertThat(countJobs("COMPLETED")).isEqualTo(1);
    }

    @Test
    void runOnce_ShouldCancelJobWithoutBuilding_WhenContentIsNewer() {
        UUID id = createArticle("an-article", "A body");
        jdbc.update("UPDATE content_item SET revision = 2 WHERE id = ?", id);

        worker.runOnce();

        assertThat(countJobs("CANCELLED_STALE")).isEqualTo(1);
        verify(builder, never()).build(any(), any());
    }

    @Test
    void runOnce_ShouldFailJob_WhenTargetRevisionDoesNotExist() {
        UUID id = UUID.randomUUID();
        LearningTestData.insertContentItem(
                jdbc, id, "ARTICLE", "an-article", PublicationStatus.DRAFT);
        jdbc.update("INSERT INTO article(content_id, body_markdown) VALUES (?, 'A body')", id);
        UUID jobId = ProjectionTestData.insertPendingJob(jdbc, id, NOW);
        jdbc.update(
                "UPDATE retrieval_projection_job SET target_revision = 5 WHERE id = ?", jobId);

        worker.runOnce();

        ProjectionTestData.StoredJob job = ProjectionTestData.readJob(jdbc, jobId);
        assertThat(job.state()).isEqualTo("FAILED");
        assertThat(job.errorCode()).isEqualTo("REVISION_INTEGRITY");
    }

    @Test
    void runOnce_ShouldRunOtherJobsAndRetryLater_WhenOneBuildFails() {
        createArticle("first-article", "First body");
        createArticle("second-article", "Second body");
        doThrow(new IllegalStateException("Boom"))
                .doCallRealMethod()
                .when(builder).build(any(), any());

        worker.runOnce();
        worker.runOnce();
        worker.runOnce();

        // The third run found nothing: the failed job is not due yet.
        assertThat(countJobs("COMPLETED")).isEqualTo(1);
        assertThat(countJobs("PENDING")).isEqualTo(1);

        clock.set(NOW.plusSeconds(5));
        worker.runOnce();

        assertThat(countJobs("COMPLETED")).isEqualTo(2);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM retrieval_entity", Long.class)).isEqualTo(2);
    }

    @Test
    void runOnce_ShouldSaveFailure_WhenStackOverflows() {
        createArticle("an-article", "A body");
        doThrow(new StackOverflowError()).when(builder).build(any(), any());

        assertThatCode(worker::runOnce).doesNotThrowAnyException();

        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM retrieval_projection_job
                 WHERE state = 'PENDING' AND last_error_code = 'PROJECTION_FAILED'
                """, Long.class)).isEqualTo(1);
    }

    @Test
    void runOnce_ShouldEmbedOutsideTransaction_WhenModelIsAvailable() {
        UUID id = createArticle("an-article", "A body");

        worker.runOnce();

        assertThat(embeddings.wasCalledInTransaction()).isFalse();
        assertThat(semanticStateOf(id)).isEqualTo("READY");
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM retrieval_projection_job
                 WHERE state = 'COMPLETED'
                   AND lexical_activated_at IS NOT NULL
                   AND semantic_completed_at IS NOT NULL
                """, Long.class)).isEqualTo(1);
    }

    @Test
    void runOnce_ShouldEndJobAsPartial_WhenModelIsUnavailable() {
        UUID id = createArticle("an-article", "A body");
        embeddings.makeUnavailable();

        worker.runOnce();
        worker.runOnce();

        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM retrieval_projection_job
                 WHERE state = 'PARTIAL' AND attempt_count = 1
                   AND last_error_code = 'MODEL_UNAVAILABLE'
                """, Long.class)).isEqualTo(1);
        assertThat(semanticStateOf(id)).isEqualTo("FAILED");
        assertThat(passageRevisionsOf(id)).isEmpty();
        // The lexical search still finds the item.
        assertThat(jdbc.queryForObject("""
                SELECT search_vector @@ plainto_tsquery('simple', 'body')
                  FROM retrieval_entity
                 WHERE content_id = ?
                """, Boolean.class, id)).isTrue();
    }

    @Test
    void runOnce_ShouldRetryAndKeepModelAvailable_WhenEmbeddingFailsOnce() {
        UUID id = createArticle("an-article", "A body");
        embeddings.failOnCall(1);

        worker.runOnce();

        assertThat(countJobs("PENDING")).isEqualTo(1);
        assertThat(semanticStateOf(id)).isEqualTo("PENDING");
        assertThat(embeddings.isAvailable()).isTrue();

        clock.set(NOW.plusSeconds(5));
        worker.runOnce();

        assertThat(countJobs("COMPLETED")).isEqualTo(1);
        assertThat(semanticStateOf(id)).isEqualTo("READY");
    }

    @Test
    void runOnce_ShouldKeepPassagesOfCurrentRevisionOnly_WhenContentChanged() {
        UUID id = createArticle("an-article", "Old body");
        worker.runOnce();
        publisher.publish(id, 1);
        articleEditor.replace(id, 2, article("an-article", "New body"));

        worker.runOnce();
        worker.runOnce();

        assertThat(passageRevisionsOf(id)).containsExactly(3L);
        assertThat(jdbc.queryForList(
                "SELECT passage_text FROM retrieval_passage WHERE content_id = ?",
                String.class, id))
                .singleElement().asString()
                .contains("New body");
        assertThat(semanticStateOf(id)).isEqualTo("READY");
    }

    private UUID createArticle(String slug, String body) {
        return articleCreator.create(article(slug, body)).id();
    }

    private static ArticleContentInput article(String slug, String body) {
        return new ArticleContentInput("A title", slug, "A summary", body, List.of());
    }

    private long countJobs(String state) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM retrieval_projection_job WHERE state = ?",
                Long.class, state);
    }

    private String semanticStateOf(UUID contentId) {
        return ProjectionTestData.readSemanticState(jdbc, contentId);
    }

    private List<Long> passageRevisionsOf(UUID contentId) {
        return jdbc.queryForList(
                "SELECT DISTINCT source_revision FROM retrieval_passage WHERE content_id = ?",
                Long.class, contentId);
    }
}
