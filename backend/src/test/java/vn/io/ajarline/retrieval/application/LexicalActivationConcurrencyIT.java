package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import vn.io.ajarline.content.contract.ArticleContentInput;
import vn.io.ajarline.content.contract.ArticleCreator;
import vn.io.ajarline.content.contract.ArticleEditor;
import vn.io.ajarline.retrieval.infrastructure.postgres.ClaimedProjectionJob;
import vn.io.ajarline.retrieval.projection.LexicalDocument;
import vn.io.ajarline.retrieval.projection.LexicalDocumentBuilder;
import vn.io.ajarline.retrieval.projection.MarkdownStructureParser;
import vn.io.ajarline.retrieval.query.TechnicalExpressionExtractor;
import vn.io.ajarline.support.ConcurrentActors;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlLockWait;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.ProjectionTestData;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class})
class LexicalActivationConcurrencyIT {

    @Autowired private ArticleCreator articleCreator;
    @Autowired private ArticleEditor articleEditor;
    @Autowired private ProjectionInputService inputs;
    @Autowired private LexicalActivationService activation;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private JdbcTemplate jdbc;

    private final MarkdownStructureParser parser = new MarkdownStructureParser();
    private final LexicalDocumentBuilder builder =
            new LexicalDocumentBuilder(new TechnicalExpressionExtractor());

    @BeforeEach
    void resetDatabase() {
        deleteRows();
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    void activate_ShouldRejectOldDocument_WhenContentChangedAfterReading() {
        UUID id = createArticle();
        ClaimedProjectionJob oldJob = runningJob(id, 1);
        LexicalDocument oldDocument = documentOf(id);
        articleEditor.replace(id, 1, article("New body"));

        RevisionCheck check = activation.activate(oldJob, oldDocument);

        assertThat(check).isEqualTo(RevisionCheck.STALE);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM retrieval_entity", Long.class)).isZero();
    }

    @Test
    void activate_ShouldKeepNewerData_WhenOlderJobRunsLater() {
        UUID id = createArticle();
        ClaimedProjectionJob oldJob = runningJob(id, 1);
        LexicalDocument oldDocument = documentOf(id);
        articleEditor.replace(id, 1, article("New body"));
        activation.activate(runningJob(id, 2), documentOf(id));

        RevisionCheck check = activation.activate(oldJob, oldDocument);

        assertThat(check).isEqualTo(RevisionCheck.STALE);
        assertThat(searchRevisionOf(id)).isEqualTo(2);
        assertThat(searchBodyOf(id)).isEqualTo("New body");
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void activate_ShouldWaitThenCancelJob_WhenWriterHasNotCommitted() throws Exception {
        UUID id = createArticle();
        ClaimedProjectionJob job = runningJob(id, 1);
        LexicalDocument document = documentOf(id);
        CountDownLatch articleChanged = new CountDownLatch(1);
        CountDownLatch releaseWriter = new CountDownLatch(1);
        CountDownLatch workerStarted = new CountDownLatch(1);
        AtomicInteger workerPid = new AtomicInteger();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        Future<ConcurrentActors.Outcome> writer = null;
        Future<ConcurrentActors.Outcome> worker = null;

        try {
            writer = executor.submit(() -> ConcurrentActors.inTransaction(
                    transactionManager, () -> {
                        articleEditor.replace(id, 1, article("New body"));
                        articleChanged.countDown();
                        ConcurrentActors.awaitLatch(
                                releaseWriter, 10, "The writer was not released.");
                        return null;
                    }));
            ConcurrentActors.awaitSignal(
                    articleChanged, writer, "The writer did not change the Article.");

            worker = executor.submit(() -> ConcurrentActors.inTransaction(
                    transactionManager, () -> {
                        workerPid.set(PostgreSqlLockWait.backendPid(jdbc));
                        workerStarted.countDown();
                        return activation.activate(job, document);
                    }));
            ConcurrentActors.awaitSignal(workerStarted, worker, "The worker did not start.");
            PostgreSqlLockWait.await(jdbc, workerPid.get());
            releaseWriter.countDown();

            assertThat(writer.get(15, TimeUnit.SECONDS).failure()).isNull();
            ConcurrentActors.Outcome outcome = worker.get(15, TimeUnit.SECONDS);
            assertThat(outcome.failure()).isNull();
            assertThat(outcome.result()).isEqualTo(RevisionCheck.STALE);
            assertThat(jdbc.queryForObject(
                    "SELECT count(*) FROM retrieval_entity", Long.class)).isZero();
        } finally {
            releaseWriter.countDown();
            ConcurrentActors.stop(executor, writer, worker);
        }
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void replace_ShouldWaitForActivation_WhenActivationHasNotCommitted() throws Exception {
        UUID id = createArticle();
        ClaimedProjectionJob job = runningJob(id, 1);
        LexicalDocument document = documentOf(id);
        CountDownLatch activated = new CountDownLatch(1);
        CountDownLatch releaseWorker = new CountDownLatch(1);
        CountDownLatch writerStarted = new CountDownLatch(1);
        AtomicInteger writerPid = new AtomicInteger();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        Future<ConcurrentActors.Outcome> worker = null;
        Future<ConcurrentActors.Outcome> writer = null;

        try {
            worker = executor.submit(() -> ConcurrentActors.inTransaction(
                    transactionManager, () -> {
                        RevisionCheck check = activation.activate(job, document);
                        activated.countDown();
                        ConcurrentActors.awaitLatch(
                                releaseWorker, 10, "The worker was not released.");
                        return check;
                    }));
            ConcurrentActors.awaitSignal(activated, worker, "The worker did not activate.");

            writer = executor.submit(() -> ConcurrentActors.inTransaction(
                    transactionManager, () -> {
                        writerPid.set(PostgreSqlLockWait.backendPid(jdbc));
                        writerStarted.countDown();
                        return articleEditor.replace(id, 1, article("New body"));
                    }));
            ConcurrentActors.awaitSignal(writerStarted, writer, "The writer did not start.");
            PostgreSqlLockWait.await(jdbc, writerPid.get());
            releaseWorker.countDown();

            ConcurrentActors.Outcome outcome = worker.get(15, TimeUnit.SECONDS);
            assertThat(outcome.failure()).isNull();
            assertThat(outcome.result()).isEqualTo(RevisionCheck.CURRENT);
            assertThat(writer.get(15, TimeUnit.SECONDS).failure()).isNull();
            assertThat(searchRevisionOf(id)).isEqualTo(1);
            // The change that waited left its own job, so the search data can catch up.
            assertThat(jdbc.queryForObject("""
                    SELECT count(*) FROM retrieval_projection_job
                     WHERE content_id = ? AND target_revision = 2 AND state = 'PENDING'
                    """, Long.class, id)).isEqualTo(1);
        } finally {
            releaseWorker.countDown();
            ConcurrentActors.stop(executor, worker, writer);
        }
    }

    private UUID createArticle() {
        return articleCreator.create(article("Old body")).id();
    }

    private static ArticleContentInput article(String body) {
        return new ArticleContentInput(
                "A title", "an-article", "A summary", body, List.of());
    }

    private ClaimedProjectionJob runningJob(UUID contentId, long targetRevision) {
        return ProjectionTestData.insertRunningJob(jdbc, contentId, targetRevision);
    }

    private LexicalDocument documentOf(UUID contentId) {
        ProjectionInput input = inputs.read(contentId).orElseThrow();
        return builder.build(input.source(), parser.parse(input.ownMarkdown()));
    }

    private long searchRevisionOf(UUID contentId) {
        return jdbc.queryForObject(
                "SELECT source_revision FROM retrieval_entity WHERE content_id = ?",
                Long.class, contentId);
    }

    private String searchBodyOf(UUID contentId) {
        return jdbc.queryForObject(
                "SELECT lexical_text_d FROM retrieval_entity WHERE content_id = ?",
                String.class, contentId);
    }
}
