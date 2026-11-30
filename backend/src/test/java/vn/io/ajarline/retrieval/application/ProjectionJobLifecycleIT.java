package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.content.contract.PublicationStatus;
import vn.io.ajarline.retrieval.infrastructure.postgres.ClaimedProjectionJob;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MutableClock;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.ProjectionTestData;
import vn.io.ajarline.support.ProjectionTestData.StoredJob;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class})
class ProjectionJobLifecycleIT {

    private static final Instant NOW = Instant.parse("2026-11-29T00:00:00Z");
    private static final Duration TIMEOUT = Duration.ofMinutes(10);

    @Autowired private ProjectionJobService jobs;
    @Autowired private MutableClock clock;
    @Autowired private JdbcTemplate jdbc;

    private final UUID contentId = UUID.randomUUID();

    @BeforeEach
    void createContent() {
        deleteRows();
        clock.set(NOW);
        LearningTestData.insertContentItem(
                jdbc, contentId, "ARTICLE", "an-article", PublicationStatus.DRAFT);
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    void claim_ShouldStartJob_WhenItIsDue() {
        UUID id = pendingJob(NOW);

        ClaimedProjectionJob claimed = jobs.claim().orElseThrow();

        assertThat(claimed).isEqualTo(new ClaimedProjectionJob(id, contentId, 1, 1));
        StoredJob job = read(id);
        assertThat(job.state()).isEqualTo("RUNNING");
        assertThat(job.attemptCount()).isEqualTo(1);
        assertThat(job.startedAt()).isEqualTo(NOW);
    }

    @Test
    void claim_ShouldTakeOldestJob_WhenSeveralJobsAreDue() {
        pendingJob(NOW.minusSeconds(1));
        UUID oldest = pendingJob(NOW.minusSeconds(60));

        assertThat(jobs.claim()).map(ClaimedProjectionJob::id).contains(oldest);
    }

    @Test
    void claim_ShouldReturnEmpty_WhenJobIsNotDueYet() {
        pendingJob(NOW.plusSeconds(1));

        assertThat(jobs.claim()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"COMPLETED", "PARTIAL", "FAILED", "CANCELLED_STALE"})
    void claim_ShouldReturnEmpty_WhenJobHasEnded(String state) {
        UUID id = pendingJob(NOW);
        jdbc.update("UPDATE retrieval_projection_job SET state = ? WHERE id = ?", state, id);

        assertThat(jobs.claim()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
            "1, PT5S",
            "2, PT30S",
            "3, PT2M"
    })
    void recordFailure_ShouldPlanNextAttempt_WhenAttemptsAreLeft(
            int attemptCount, Duration delay) {
        ClaimedProjectionJob running = runningJob(attemptCount, NOW);

        jobs.recordFailure(running, new IllegalStateException("Boom"));

        StoredJob job = read(running.id());
        assertThat(job.state()).isEqualTo("PENDING");
        assertThat(job.availableAt()).isEqualTo(NOW.plus(delay));
        assertThat(job.startedAt()).isNull();
        assertThat(job.finishedAt()).isNull();
        assertThat(job.errorCode()).isEqualTo("PROJECTION_FAILED");
        assertThat(job.errorMessage()).isEqualTo("java.lang.IllegalStateException: Boom");
    }

    @Test
    void recordFailure_ShouldFailJob_WhenNoAttemptIsLeft() {
        ClaimedProjectionJob running = runningJob(4, NOW);

        jobs.recordFailure(running, new IllegalStateException("Boom"));

        StoredJob job = read(running.id());
        assertThat(job.state()).isEqualTo("FAILED");
        assertThat(job.finishedAt()).isEqualTo(NOW);
        assertThat(job.errorCode()).isEqualTo("PROJECTION_FAILED");
    }

    @Test
    void recordFailure_ShouldCutMessage_WhenItIsTooLong() {
        ClaimedProjectionJob running = runningJob(1, NOW);

        jobs.recordFailure(running, new IllegalStateException("x".repeat(1000)));

        assertThat(read(running.id()).errorMessage()).hasSize(500);
    }

    @Test
    void recordFailure_ShouldDoNothing_WhenContentWasDeleted() {
        ClaimedProjectionJob running = runningJob(1, NOW);
        LearningTestData.deleteAll(jdbc);

        assertThatCode(() -> jobs.recordFailure(running, new IllegalStateException("Boom")))
                .doesNotThrowAnyException();
    }

    @Test
    void recover_ShouldQueueJobAgain_WhenItRunsTooLong() {
        ClaimedProjectionJob running = runningJob(3, NOW.minus(TIMEOUT).minusSeconds(1));

        jobs.recover();

        StoredJob job = read(running.id());
        assertThat(job.state()).isEqualTo("PENDING");
        assertThat(job.attemptCount()).isEqualTo(3);
        assertThat(job.availableAt()).isEqualTo(NOW);
        assertThat(job.startedAt()).isNull();
        assertThat(job.errorCode()).isEqualTo("WORKER_TIMEOUT");
    }

    @Test
    void recover_ShouldFailJob_WhenLastAttemptRunsTooLong() {
        ClaimedProjectionJob running = runningJob(4, NOW.minus(TIMEOUT).minusSeconds(1));

        jobs.recover();

        StoredJob job = read(running.id());
        assertThat(job.state()).isEqualTo("FAILED");
        assertThat(job.finishedAt()).isEqualTo(NOW);
        assertThat(job.errorCode()).isEqualTo("WORKER_TIMEOUT");
    }

    @Test
    void recover_ShouldKeepJobRunning_WhenTimeLimitIsNotPassed() {
        ClaimedProjectionJob running = runningJob(1, NOW.minus(TIMEOUT));

        jobs.recover();

        assertThat(read(running.id()).state()).isEqualTo("RUNNING");
    }

    @Test
    void recordFailure_ShouldEndJobAsPartial_WhenNoAttemptIsLeftAfterLexical() {
        ProjectionTestData.insertSearchData(jdbc, contentId, 1, "PENDING");
        ClaimedProjectionJob running = lexicalDoneJob(4, NOW);

        jobs.recordFailure(running, new IllegalStateException("Boom"));

        StoredJob job = read(running.id());
        assertThat(job.state()).isEqualTo("PARTIAL");
        assertThat(job.finishedAt()).isEqualTo(NOW);
        assertThat(job.errorCode()).isEqualTo("PROJECTION_FAILED");
        assertThat(semanticState()).isEqualTo("FAILED");
    }

    @Test
    void recordFailure_ShouldKeepSemanticState_WhenSearchDataHasAnotherRevision() {
        ProjectionTestData.insertSearchData(jdbc, contentId, 2, "READY");
        ClaimedProjectionJob running = lexicalDoneJob(4, NOW);

        jobs.recordFailure(running, new IllegalStateException("Boom"));

        assertThat(read(running.id()).state()).isEqualTo("PARTIAL");
        assertThat(semanticState()).isEqualTo("READY");
    }

    @Test
    void recover_ShouldEndJobAsPartial_WhenLastAttemptTimesOutAfterLexical() {
        ProjectionTestData.insertSearchData(jdbc, contentId, 1, "PENDING");
        ClaimedProjectionJob running = lexicalDoneJob(4, NOW.minus(TIMEOUT).minusSeconds(1));

        jobs.recover();

        StoredJob job = read(running.id());
        assertThat(job.state()).isEqualTo("PARTIAL");
        assertThat(job.finishedAt()).isEqualTo(NOW);
        assertThat(job.errorCode()).isEqualTo("WORKER_TIMEOUT");
        assertThat(semanticState()).isEqualTo("FAILED");
    }

    @Test
    void partial_ShouldEndJobAtOnce_WhenAttemptsAreLeft() {
        ProjectionTestData.insertSearchData(jdbc, contentId, 1, "PENDING");
        ClaimedProjectionJob running = lexicalDoneJob(1, NOW);

        jobs.partial(running);

        StoredJob job = read(running.id());
        assertThat(job.state()).isEqualTo("PARTIAL");
        assertThat(job.errorCode()).isEqualTo("MODEL_UNAVAILABLE");
        assertThat(semanticState()).isEqualTo("FAILED");
    }

    @Test
    void partial_ShouldChangeNothing_WhenJobIsNoLongerRunning() {
        ProjectionTestData.insertSearchData(jdbc, contentId, 1, "PENDING");
        ClaimedProjectionJob running = lexicalDoneJob(1, NOW);
        jdbc.update("UPDATE retrieval_projection_job SET state = 'PENDING' WHERE id = ?",
                running.id());

        jobs.partial(running);

        assertThat(read(running.id()).state()).isEqualTo("PENDING");
        assertThat(semanticState()).isEqualTo("PENDING");
    }

    private UUID pendingJob(Instant availableAt) {
        return ProjectionTestData.insertPendingJob(jdbc, contentId, availableAt);
    }

    private ClaimedProjectionJob runningJob(int attemptCount, Instant startedAt) {
        return ProjectionTestData.insertRunningJob(jdbc, contentId, attemptCount, startedAt);
    }

    private ClaimedProjectionJob lexicalDoneJob(int attemptCount, Instant startedAt) {
        ClaimedProjectionJob job = runningJob(attemptCount, startedAt);
        OffsetDateTime time = startedAt.atOffset(ZoneOffset.UTC);
        jdbc.update("UPDATE retrieval_projection_job SET lexical_activated_at = ? WHERE id = ?",
                time, job.id());
        return job;
    }

    private String semanticState() {
        return ProjectionTestData.readSemanticState(jdbc, contentId);
    }

    private StoredJob read(UUID jobId) {
        return ProjectionTestData.readJob(jdbc, jobId);
    }
}
