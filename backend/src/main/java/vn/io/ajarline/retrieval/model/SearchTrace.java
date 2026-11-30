package vn.io.ajarline.retrieval.model;

import vn.io.ajarline.retrieval.query.AliasExpansion;
import vn.io.ajarline.retrieval.query.QueryAnalysis;
import vn.io.ajarline.retrieval.semantic.EmbeddingModel;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * What one finished search did. It holds no body text and no passage.
 *
 * @param policy the retrieval policy that ran
 * @param vocabularyVersion null when the vocabulary was not read or the read failed
 * @param aliasFailure the failure type of the alias step; null when it did not fail
 * @param embeddingModel the model of the query vector; null when the semantic branch
 *        did not run
 * @param decisions every ranked candidate with its Gate result, in rank order
 * @param droppedIds accepted ids that were not public at the final check
 */
public record SearchTrace(
        SearchRequest request,
        String policy,
        String configVersion,
        Long vocabularyVersion,
        String aliasFailure,
        EmbeddingModel embeddingModel,
        QueryAnalysis analysis,
        List<AliasExpansion> expansions,
        List<GateDecision> decisions,
        List<UUID> droppedIds,
        List<UUID> returnedIds,
        boolean hasMore,
        boolean noRelevantResult,
        Duration duration
) {

    public SearchTrace {
        expansions = List.copyOf(expansions);
        decisions = List.copyOf(decisions);
        droppedIds = List.copyOf(droppedIds);
        returnedIds = List.copyOf(returnedIds);
    }
}
