package vn.io.ajarline.retrieval.contract;

import java.util.HashSet;
import java.util.List;
import java.util.UUID;

/**
 * The answer of one search for evaluation. It holds ids and versions only, never text.
 *
 * @param policyRan differs from the requested policy when the search is degraded
 * @param vocabularyVersion null when the alias vocabulary was not read
 * @param modelRevision null when no embedding model was used
 */
public record EvaluationResult(
        List<UUID> ids,
        SearchPolicy policyRan,
        boolean degraded,
        String configVersion,
        Long vocabularyVersion,
        String modelRevision
) {

    public EvaluationResult {
        if (ids == null || policyRan == null || configVersion == null) {
            throw new IllegalArgumentException(
                    "ids, policyRan and configVersion are required.");
        }
        ids = List.copyOf(ids);
        if (new HashSet<>(ids).size() != ids.size()) {
            throw new IllegalArgumentException("ids must not repeat.");
        }
    }
}
