package vn.io.ajarline.retrieval.model;

import vn.io.ajarline.retrieval.query.AliasExpansion;
import vn.io.ajarline.retrieval.query.QueryAnalysis;
import vn.io.ajarline.retrieval.semantic.EmbeddingModel;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * What one finished search did. It holds no body text and no passage.
 *
 * @param requestedPolicy the retrieval policy that the caller asked for
 * @param policy the retrieval policy that ran
 * @param vocabularyVersion null when the lexical branch did not finish or the
 *        vocabulary read failed
 * @param aliasFailure the failure type of the alias step; null when it did not fail
 * @param embeddingModel the model of the query vector; null when the semantic branch
 *        did not finish
 * @param fallbackReason why the requested policy could not run; null when it ran
 * @param rerankNow the time that News ages were measured from; null when no age was
 *        needed
 * @param decisions every ranked candidate with its Gate result, in rank order
 * @param droppedIds accepted ids that were not public at the final check
 */
public record SearchTrace(
        SearchRequest request,
        String requestedPolicy,
        String policy,
        String configVersion,
        Long vocabularyVersion,
        String aliasFailure,
        EmbeddingModel embeddingModel,
        String fallbackReason,
        Instant rerankNow,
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
