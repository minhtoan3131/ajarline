package vn.io.ajarline.retrieval.model;

/**
 * Why one content item is near the query in meaning. The values come from the best
 * passage of the item. It holds no text and no vector.
 *
 * @param passageOrdinal position of that passage in the item, starting at 0
 * @param sourceRevision content revision that the passage was built from
 * @param similarity cosine similarity of the query and the passage, from -1 to 1
 */
public record SemanticEvidence(int passageOrdinal, long sourceRevision, double similarity) {

    public SemanticEvidence {
        // A NaN value fails both comparisons.
        if (passageOrdinal < 0 || sourceRevision < 1
                || !(similarity >= -1 && similarity <= 1)) {
            throw new IllegalArgumentException(
                    "passageOrdinal must be at least 0, sourceRevision at least 1 "
                            + "and similarity from -1 to 1.");
        }
    }
}
