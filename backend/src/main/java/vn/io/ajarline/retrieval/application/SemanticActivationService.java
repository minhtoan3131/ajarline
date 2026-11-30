package vn.io.ajarline.retrieval.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.content.contract.ProjectionSourceReader;
import vn.io.ajarline.retrieval.infrastructure.postgres.ClaimedProjectionJob;
import vn.io.ajarline.retrieval.infrastructure.postgres.SemanticProjectionStore;
import vn.io.ajarline.retrieval.projection.Passage;
import vn.io.ajarline.retrieval.semantic.Embedding;
import vn.io.ajarline.retrieval.semantic.EmbeddingModel;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.OptionalLong;

/**
 * Makes built passages the semantic search data of their content item.
 */
@Service
public class SemanticActivationService {

    private final ProjectionSourceReader sources;
    private final SemanticProjectionStore projections;
    private final ProjectionJobService jobs;
    private final Clock clock;

    public SemanticActivationService(ProjectionSourceReader sources,
                                     SemanticProjectionStore projections,
                                     ProjectionJobService jobs,
                                     Clock clock) {
        this.sources = sources;
        this.projections = projections;
        this.jobs = jobs;
        this.clock = clock;
    }

    /**
     * Replaces all passages of the item and ends the job, only when the content and its
     * search data both have the target revision of the job. Otherwise the old passages
     * stay and the job ends to match. When the content is gone, nothing is written.
     *
     * @param embeddings the vector of each passage, in the same order as the passages
     * @return true when the passages were saved
     * @throws IllegalStateException when the job is no longer running; nothing changes
     */
    @Transactional
    public boolean activate(ClaimedProjectionJob job, EmbeddingModel model,
                            List<Passage> passages, List<Embedding> embeddings) {
        // Lock first, then compare. The content row is also the first lock of a content
        // change and of the lexical activation, so they cannot deadlock.
        RevisionCheck check = RevisionCheck.of(
                job.targetRevision(), sources.lockRevisionOf(job.contentId()));
        switch (check) {
            case CURRENT -> {
                OptionalLong searchRevision = projections.sourceRevisionOf(job.contentId());
                if (!searchRevision.equals(OptionalLong.of(job.targetRevision()))) {
                    jobs.failSearchDataMismatch(job);
                    return false;
                }
                save(job, model, passages, embeddings);
                return true;
            }
            case STALE -> jobs.cancelStale(job);
            case AHEAD -> jobs.failIntegrity(job);
            case GONE -> {
            }
        }
        return false;
    }

    private void save(ClaimedProjectionJob job, EmbeddingModel model,
                      List<Passage> passages, List<Embedding> embeddings) {
        Instant now = clock.instant();
        projections.replacePassages(
                job.contentId(), job.targetRevision(), model, passages, embeddings, now);
        projections.markReady(job.contentId(), now);
        // Last, so a job that was taken away rolls back the new passages.
        jobs.completeSemantic(job);
    }
}
