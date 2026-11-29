package vn.io.ajarline.retrieval.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.io.ajarline.retrieval.infrastructure.postgres.ClaimedProjectionJob;
import vn.io.ajarline.retrieval.projection.LexicalDocument;
import vn.io.ajarline.retrieval.projection.LexicalDocumentBuilder;
import vn.io.ajarline.retrieval.projection.MarkdownStructureParser;

import java.util.Optional;
import java.util.OptionalLong;

/**
 * Builds the search data that projection jobs ask for, one job at a time.
 *
 * <p>This class has no transaction. Each step uses its own, so no lock or database
 * connection is held while Markdown is parsed, and a failure can still be saved after
 * a step rolled back.</p>
 */
@Component
public class ProjectionWorker {

    private static final Logger log = LoggerFactory.getLogger(ProjectionWorker.class);

    private final ProjectionJobService jobs;
    private final ProjectionInputService inputs;
    private final MarkdownStructureParser parser;
    private final LexicalDocumentBuilder builder;
    private final LexicalActivationService activation;

    public ProjectionWorker(ProjectionJobService jobs,
                            ProjectionInputService inputs,
                            MarkdownStructureParser parser,
                            LexicalDocumentBuilder builder,
                            LexicalActivationService activation) {
        this.jobs = jobs;
        this.inputs = inputs;
        this.parser = parser;
        this.builder = builder;
        this.activation = activation;
    }

    /**
     * Recovers stopped jobs, then handles at most one due job. A failure is saved or
     * logged, and is not thrown to the caller.
     */
    @Scheduled(fixedDelayString = "${ajarline.projection.worker.delay}")
    public void runOnce() {
        Optional<ClaimedProjectionJob> claimed;
        try {
            jobs.recover();
            claimed = jobs.claim();
        } catch (RuntimeException failure) {
            // No job was taken, so no attempt is lost. The next run tries again.
            log.warn("Cannot take a projection job", failure);
            return;
        }
        claimed.ifPresent(this::process);
    }

    private void process(ClaimedProjectionJob job) {
        try {
            project(job);
        } catch (RuntimeException | StackOverflowError failure) {
            // Very deep Markdown can overflow the stack. Other errors are not caught:
            // the job stays running until it times out.
            recordFailure(job, failure);
        }
    }

    private void project(ClaimedProjectionJob job) {
        Optional<ProjectionInput> input = inputs.read(job.contentId());
        if (input.isEmpty()) {
            // The content was deleted, and its jobs went with it.
            return;
        }
        // This early check only saves work. The activation checks again under a lock.
        RevisionCheck check = RevisionCheck.of(
                job.targetRevision(), OptionalLong.of(input.get().currentRevision()));
        switch (check) {
            case CURRENT -> activation.activate(job, documentOf(input.get()));
            case STALE -> jobs.cancelStale(job);
            case AHEAD -> jobs.failIntegrity(job);
            case GONE -> {
            }
        }
    }

    private LexicalDocument documentOf(ProjectionInput input) {
        return builder.build(input.source(), parser.parse(input.ownMarkdown()));
    }

    private void recordFailure(ClaimedProjectionJob job, Throwable failure) {
        try {
            jobs.recordFailure(job, failure);
        } catch (RuntimeException saveFailure) {
            saveFailure.addSuppressed(failure);
            log.error("Cannot save the failure of projection job {}. It stays running "
                    + "until it times out", job.id(), saveFailure);
        }
    }
}
