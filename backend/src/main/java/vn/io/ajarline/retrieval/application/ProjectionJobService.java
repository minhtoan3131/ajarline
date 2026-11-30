package vn.io.ajarline.retrieval.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.retrieval.infrastructure.postgres.ClaimedProjectionJob;
import vn.io.ajarline.retrieval.infrastructure.postgres.ProjectionJobStore;
import vn.io.ajarline.retrieval.infrastructure.postgres.SemanticProjectionStore;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Moves projection jobs between states.
 *
 * <p>A job that cannot finish ends as partial when it made the lexical data active, so
 * the item can still be found by its words. Otherwise it ends as failed.</p>
 */
@Service
public class ProjectionJobService {

    private static final Logger log = LoggerFactory.getLogger(ProjectionJobService.class);

    private static final String PROJECTION_FAILED = "PROJECTION_FAILED";
    private static final String WORKER_TIMEOUT = "WORKER_TIMEOUT";
    private static final String REVISION_INTEGRITY = "REVISION_INTEGRITY";
    private static final String MODEL_UNAVAILABLE = "MODEL_UNAVAILABLE";

    private static final String TIMEOUT_MESSAGE = "The job ran longer than the time limit";
    private static final String MODEL_UNAVAILABLE_MESSAGE =
            "The embedding model is not available";
    private static final int MAX_MESSAGE_LENGTH = 500;

    private final ProjectionJobStore jobs;
    private final SemanticProjectionStore semanticData;
    private final ProjectionRetryPolicy retryPolicy;
    private final ProjectionWorkerProperties properties;
    private final Clock clock;

    public ProjectionJobService(ProjectionJobStore jobs,
                                SemanticProjectionStore semanticData,
                                ProjectionRetryPolicy retryPolicy,
                                ProjectionWorkerProperties properties,
                                Clock clock) {
        this.jobs = jobs;
        this.semanticData = semanticData;
        this.retryPolicy = retryPolicy;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Handles the jobs that stayed running for too long, for example after the
     * application stopped. A job with an attempt left is due again. Other jobs end,
     * so a job that stops the application cannot run forever.
     */
    @Transactional
    public void recover() {
        Instant now = clock.instant();
        Instant startedBefore = now.minus(properties.runningTimeout());
        for (ClaimedProjectionJob job : jobs.partialTimedOut(startedBefore,
                ProjectionRetryPolicy.MAX_ATTEMPTS, WORKER_TIMEOUT, TIMEOUT_MESSAGE, now)) {
            markSemanticFailed(job, now);
            log.error("Projection job {} of content {} is partial: "
                    + "it timed out on its last attempt", job.id(), job.contentId());
        }
        for (UUID jobId : jobs.failTimedOut(startedBefore, ProjectionRetryPolicy.MAX_ATTEMPTS,
                WORKER_TIMEOUT, TIMEOUT_MESSAGE, now)) {
            log.error("Projection job {} failed: it timed out on its last attempt", jobId);
        }
        int retried = jobs.retryTimedOut(startedBefore, ProjectionRetryPolicy.MAX_ATTEMPTS,
                WORKER_TIMEOUT, TIMEOUT_MESSAGE, now);
        if (retried > 0) {
            log.warn("{} projection jobs timed out and are pending again", retried);
        }
    }

    /**
     * Takes one due job. The job is running when this method returns.
     */
    @Transactional
    public Optional<ClaimedProjectionJob> claim() {
        return jobs.claim(clock.instant());
    }

    /**
     * Saves the failure of an attempt. The job waits for the next attempt, or ends when
     * none is left. Nothing changes when the job is no longer running.
     */
    @Transactional
    public void recordFailure(ClaimedProjectionJob job, Throwable failure) {
        Instant now = clock.instant();
        String message = errorMessageOf(failure);
        Optional<Duration> delay = retryPolicy.delayAfter(job.attemptCount());
        if (delay.isPresent()) {
            if (jobs.retry(job.id(), now.plus(delay.get()), PROJECTION_FAILED, message)) {
                log.warn("Projection job {} of content {} failed on attempt {} and will retry",
                        job.id(), job.contentId(), job.attemptCount(), failure);
            }
        } else if (jobs.partial(job.id(), PROJECTION_FAILED, message, now)) {
            markSemanticFailed(job, now);
            log.error("Projection job {} of content {} is partial: "
                            + "its semantic data failed on the last attempt",
                    job.id(), job.contentId(), failure);
        } else if (jobs.fail(job.id(), PROJECTION_FAILED, message, now)) {
            log.error("Projection job {} of content {} failed on its last attempt",
                    job.id(), job.contentId(), failure);
        }
    }

    /**
     * Ends a job as partial at once, because the embedding model is not available. A new
     * attempt cannot fix this. Nothing changes when the job is no longer running or its
     * lexical data is not active.
     */
    @Transactional
    public void partial(ClaimedProjectionJob job) {
        Instant now = clock.instant();
        if (jobs.partial(job.id(), MODEL_UNAVAILABLE, MODEL_UNAVAILABLE_MESSAGE, now)) {
            markSemanticFailed(job, now);
            log.warn("Projection job {} of content {} is partial: {}",
                    job.id(), job.contentId(), MODEL_UNAVAILABLE);
        }
    }

    /**
     * Records the active lexical data in the transaction that saved it. The job stays
     * running.
     *
     * @throws IllegalStateException when the job is no longer running, so the saved data
     *         rolls back
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void markLexicalActivated(ClaimedProjectionJob job) {
        if (!jobs.markLexicalActivated(job.id(), clock.instant())) {
            throw new IllegalStateException("Projection job is not running: " + job.id());
        }
    }

    /**
     * Completes a job in the transaction that saved its passages.
     *
     * @throws IllegalStateException when the job is no longer running, so the saved data
     *         rolls back
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void completeSemantic(ClaimedProjectionJob job) {
        if (!jobs.completeSemantic(job.id(), clock.instant())) {
            throw new IllegalStateException("Projection job is not running: " + job.id());
        }
    }

    @Transactional
    public void cancelStale(ClaimedProjectionJob job) {
        if (jobs.cancelStale(job.id(), clock.instant())) {
            log.debug("Projection job {} is stale: content {} is newer than revision {}",
                    job.id(), job.contentId(), job.targetRevision());
        }
    }

    /**
     * Fails a job that asks for a revision that its content does not have.
     */
    @Transactional
    public void failIntegrity(ClaimedProjectionJob job) {
        failForBrokenData(job, "Target revision %d is newer than the content revision"
                .formatted(job.targetRevision()));
    }

    /**
     * Fails a job whose content has the target revision while the saved search data does
     * not. A new attempt cannot fix this.
     */
    @Transactional
    public void failSearchDataMismatch(ClaimedProjectionJob job) {
        failForBrokenData(job, "Search data does not have target revision %d"
                .formatted(job.targetRevision()));
    }

    private void failForBrokenData(ClaimedProjectionJob job, String message) {
        if (jobs.fail(job.id(), REVISION_INTEGRITY, message, clock.instant())) {
            log.error("Projection job {} of content {} failed: {}",
                    job.id(), job.contentId(), message);
        }
    }

    private void markSemanticFailed(ClaimedProjectionJob job, Instant now) {
        semanticData.markFailed(job.contentId(), job.targetRevision(), now);
    }

    // The column is short. The log keeps the full stack trace.
    private static String errorMessageOf(Throwable failure) {
        String message = failure.toString();
        return message.length() <= MAX_MESSAGE_LENGTH
                ? message
                : message.substring(0, MAX_MESSAGE_LENGTH);
    }
}
