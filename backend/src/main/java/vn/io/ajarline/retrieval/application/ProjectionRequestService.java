package vn.io.ajarline.retrieval.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.content.contract.ProjectionRequestPort;
import vn.io.ajarline.content.contract.ProjectionTarget;
import vn.io.ajarline.retrieval.infrastructure.postgres.ProjectionJobStore;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;

/**
 * Saves a projection job for every requested content revision.
 */
@Service
public class ProjectionRequestService implements ProjectionRequestPort {

    private final ProjectionJobStore jobs;
    private final Clock clock;

    public ProjectionRequestService(ProjectionJobStore jobs, Clock clock) {
        this.jobs = jobs;
        this.clock = clock;
    }

    // MANDATORY: a job saved in its own transaction could stay after the content change
    // rolls back, or be lost after the change commits.
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void request(Collection<ProjectionTarget> targets) {
        Instant now = clock.instant();
        for (ProjectionTarget target : targets) {
            jobs.insertPending(target, now);
        }
    }
}
