package vn.io.ajarline.retrieval.model;

import java.util.List;
import java.util.Set;

/**
 * Why one content item matches the query.
 *
 * @param matchedUnits the query units found outside code blocks
 * @param originalUnits the matched units that were found with the typed text
 * @param totalUnits how many units the query has
 * @param phraseMatched whether a quoted phrase matched outside code blocks
 * @param bestField the strongest matched part; null when only exact lookups matched
 * @param ftsRank the sum of the full text ranks
 */
public record LexicalEvidence(
        Set<Integer> matchedUnits,
        Set<Integer> originalUnits,
        int totalUnits,
        List<ExactHit> exactHits,
        boolean phraseMatched,
        LexicalField bestField,
        double ftsRank
) {

    public LexicalEvidence {
        matchedUnits = Set.copyOf(matchedUnits);
        originalUnits = Set.copyOf(originalUnits);
        exactHits = List.copyOf(exactHits);
    }

    /**
     * Returns the share of query units that matched, from 0 to 1. A query without
     * units gives 0.
     */
    public double quality() {
        return totalUnits == 0 ? 0 : (double) matchedUnits.size() / totalUnits;
    }
}
