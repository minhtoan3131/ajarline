package vn.io.ajarline.retrieval.application;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionException;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.SearchRequest;
import vn.io.ajarline.retrieval.query.QueryAnalysis;
import vn.io.ajarline.retrieval.semantic.Embedding;
import vn.io.ajarline.retrieval.semantic.EmbeddingModel;
import vn.io.ajarline.retrieval.semantic.EmbeddingService;

import java.util.List;

/**
 * Finds the ranked candidates of one search by the meaning of the query.
 *
 * <p>A missing model, a failed embedding or a failed read becomes
 * {@link BranchUnavailableException}. Other failures are bugs and are not changed.</p>
 */
@Component
class SemanticBranch {

    private final EmbeddingService embeddings;
    private final SemanticCandidateService candidates;

    SemanticBranch(EmbeddingService embeddings, SemanticCandidateService candidates) {
        this.embeddings = embeddings;
        this.candidates = candidates;
    }

    Result run(SearchRequest request, QueryAnalysis analysis) {
        // The model state is decided at startup, so no new load is tried here.
        if (!embeddings.isAvailable()) {
            throw BranchUnavailableException.modelUnavailable();
        }
        // The query keeps every word. No alias or other term is added.
        // This runs outside a transaction, because the model needs some CPU time.
        Embedding query = embed(analysis.normalized());
        EmbeddingModel model = embeddings.model();
        try {
            return new Result(candidates.find(query, model, request.types()), model);
        } catch (DataAccessException | TransactionException failure) {
            throw BranchUnavailableException.causedBy(failure);
        }
    }

    // The port throws these two types. They mean a branch failure only in this call.
    private Embedding embed(String text) {
        try {
            return embeddings.embedQuery(text);
        } catch (IllegalStateException | IllegalArgumentException failure) {
            throw BranchUnavailableException.causedBy(failure);
        }
    }

    /**
     * @param candidates in rank order
     * @param embeddingModel null when the branch did not run
     */
    record Result(List<RetrievalCandidate> candidates, EmbeddingModel embeddingModel) {

        static final Result NOT_RUN = new Result(List.of(), null);

        Result {
            candidates = List.copyOf(candidates);
        }
    }
}
