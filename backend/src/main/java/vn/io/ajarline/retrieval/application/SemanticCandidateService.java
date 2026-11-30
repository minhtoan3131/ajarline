package vn.io.ajarline.retrieval.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.PublicContentQuery;
import vn.io.ajarline.retrieval.infrastructure.postgres.SemanticSearchStore;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.semantic.Embedding;
import vn.io.ajarline.retrieval.semantic.EmbeddingModel;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Finds the semantic candidates of public content.
 *
 * <p>Only items that are public now and have one of the asked types are compared. So a
 * hidden item never takes the place of a public one when the candidates are cut.</p>
 */
@Service
public class SemanticCandidateService {

    private final PublicContentQuery publicContent;
    private final SemanticSearchStore store;
    private final RetrievalConfig config;

    public SemanticCandidateService(
            PublicContentQuery publicContent,
            SemanticSearchStore store,
            RetrievalConfig config) {
        this.publicContent = publicContent;
        this.store = store;
        this.config = config;
    }

    /**
     * Returns the candidates in rank order.
     */
    // One snapshot. The worker cannot change the passages between the two queries.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<RetrievalCandidate> find(
            Embedding query, EmbeddingModel model, Set<ContentType> types) {
        Set<UUID> publicIds = publicContent.findAllPublicIds(types);
        if (publicIds.isEmpty()) {
            return List.of();
        }
        return store.findBest(query, model, publicIds, config.semanticCandidateLimit());
    }
}
