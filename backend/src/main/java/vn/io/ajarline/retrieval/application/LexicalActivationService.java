package vn.io.ajarline.retrieval.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.content.contract.ProjectionSourceReader;
import vn.io.ajarline.retrieval.infrastructure.postgres.ClaimedProjectionJob;
import vn.io.ajarline.retrieval.infrastructure.postgres.LexicalProjectionStore;
import vn.io.ajarline.retrieval.projection.LexicalDocument;
import vn.io.ajarline.retrieval.projection.LexicalDocumentBuilder;

import java.time.Clock;

/**
 * Makes a built document the search data of its content item.
 */
@Service
public class LexicalActivationService {

    private final ProjectionSourceReader sources;
    private final LexicalProjectionStore projections;
    private final ProjectionJobService jobs;
    private final Clock clock;

    public LexicalActivationService(ProjectionSourceReader sources,
                                    LexicalProjectionStore projections,
                                    ProjectionJobService jobs,
                                    Clock clock) {
        this.sources = sources;
        this.projections = projections;
        this.jobs = jobs;
        this.clock = clock;
    }

    /**
     * Saves the document only when the content still has the target revision of the job.
     * The job then stays running for the semantic data. A job with another revision
     * ends. When the content is gone, nothing is written: its jobs are gone too.
     *
     * @return {@link RevisionCheck#CURRENT} when the document was saved
     */
    @Transactional
    public RevisionCheck activate(ClaimedProjectionJob job, LexicalDocument document) {
        // Lock first, then compare. No writer can change the content before the commit.
        // The content row is also the first lock of this transaction, as it is for a
        // content change, so the two cannot deadlock.
        RevisionCheck check = RevisionCheck.of(
                job.targetRevision(), sources.lockRevisionOf(job.contentId()));
        switch (check) {
            case CURRENT -> save(job, document);
            case STALE -> jobs.cancelStale(job);
            case AHEAD -> jobs.failIntegrity(job);
            case GONE -> {
            }
        }
        return check;
    }

    private void save(ClaimedProjectionJob job, LexicalDocument document) {
        projections.upsertEntity(job.contentId(), job.targetRevision(),
                LexicalDocumentBuilder.PROJECTION_VERSION, document, clock.instant());
        projections.replaceExpressions(
                job.contentId(), job.targetRevision(), document.expressions());
        jobs.markLexicalActivated(job);
    }
}
