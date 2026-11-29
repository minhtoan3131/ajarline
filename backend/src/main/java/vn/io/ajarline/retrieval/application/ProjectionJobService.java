package vn.io.ajarline.retrieval.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.retrieval.infrastructure.postgres.ClaimedProjectionJob;
import vn.io.ajarline.retrieval.infrastructure.postgres.ProjectionJobStore;

import java.time.Clock;

/**
 * Moves projection jobs between states.
 */
@Service
public class ProjectionJobService {

    private static final Logger log = LoggerFactory.getLogger(ProjectionJobService.class);

    private static final String REVISION_INTEGRITY = "REVISION_INTEGRITY";

    private final ProjectionJobStore jobs;
    private final Clock clock;

    public ProjectionJobService(ProjectionJobStore jobs, Clock clock) {
        this.jobs = jobs;
        this.clock = clock;
    }

    /**
     * Completes a job in the transaction that saved its search data.
     *
     * @throws IllegalStateException when the job is no longer running, so the saved data
     *         rolls back
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void complete(ClaimedProjectionJob job) {
        if (!jobs.complete(job.id(), clock.instant())) {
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
        String message = "Target revision %d is newer than the content revision"
                .formatted(job.targetRevision());
        if (jobs.fail(job.id(), REVISION_INTEGRITY, message, clock.instant())) {
            log.error("Projection job {} of content {} failed: {}",
                    job.id(), job.contentId(), message);
        }
    }
}
