package vn.io.ajarline.retrieval.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.ProjectionRequestPort;
import vn.io.ajarline.content.contract.ProjectionSourceReader;
import vn.io.ajarline.content.contract.ProjectionTarget;
import vn.io.ajarline.content.contract.PublicContentQuery;
import vn.io.ajarline.retrieval.contract.CorpusProjection;
import vn.io.ajarline.retrieval.contract.ProjectionOutcome;
import vn.io.ajarline.retrieval.contract.ProjectionTimeoutException;
import vn.io.ajarline.retrieval.infrastructure.postgres.CorpusStateStore;
import vn.io.ajarline.retrieval.infrastructure.postgres.ProjectionJobStore;

import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Asks for the search data of all public content and waits for the projection worker.
 * The wait has no transaction, so no connection is held while the worker runs.
 */
@Service
public class CorpusProjectionService implements CorpusProjection {

    private static final Duration POLL_INTERVAL = Duration.ofMillis(200);
    private static final String PENDING = "PENDING";
    private static final String RUNNING = "RUNNING";

    private final PublicContentQuery publicContent;
    private final ProjectionSourceReader sources;
    private final ProjectionRequestPort requests;
    private final ProjectionJobStore jobs;
    private final CorpusStateStore state;
    private final TransactionTemplate transactions;

    public CorpusProjectionService(
            PublicContentQuery publicContent,
            ProjectionSourceReader sources,
            ProjectionRequestPort requests,
            ProjectionJobStore jobs,
            CorpusStateStore state,
            TransactionTemplate transactions) {
        this.publicContent = publicContent;
        this.sources = sources;
        this.requests = requests;
        this.jobs = jobs;
        this.state = state;
        this.transactions = transactions;
    }

    @Override
    public ProjectionOutcome projectAndAwait(Duration timeout) {
        if (timeout == null || timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("timeout must be more than zero.");
        }
        RequestedJobs requested = requestJobs();

        long deadline = System.nanoTime() + timeout.toNanos();
        Map<String, Long> jobsByState = jobs.countByState(requested.targets());
        while (hasOpenJob(jobsByState)) {
            if (System.nanoTime() - deadline > 0) {
                throw new ProjectionTimeoutException(jobsByState);
            }
            pause();
            jobsByState = jobs.countByState(requested.targets());
        }

        CorpusStateStore.EntityCounts counts = state.countEntities(requested.publicIds());
        return new ProjectionOutcome(
                requested.publicIds(), counts.entities(), counts.semanticReady(), jobsByState);
    }

    // The request port needs the transaction of its caller.
    private RequestedJobs requestJobs() {
        return transactions.execute(status -> {
            Set<UUID> publicIds = publicContent.findAllPublicIds(EnumSet.allOf(ContentType.class));
            List<ProjectionTarget> targets = new ArrayList<>();
            for (UUID contentId : publicIds) {
                // An item that was deleted since the read has no revision and is skipped.
                sources.revisionOf(contentId).ifPresent(
                        revision -> targets.add(new ProjectionTarget(contentId, revision)));
            }
            requests.request(targets);
            return new RequestedJobs(publicIds, targets);
        });
    }

    private record RequestedJobs(Set<UUID> publicIds, List<ProjectionTarget> targets) {
    }

    private static boolean hasOpenJob(Map<String, Long> jobsByState) {
        return jobsByState.getOrDefault(PENDING, 0L) + jobsByState.getOrDefault(RUNNING, 0L) > 0;
    }

    private static void pause() {
        try {
            Thread.sleep(POLL_INTERVAL);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Waiting for projection was interrupted.", interrupted);
        }
    }
}
