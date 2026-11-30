package vn.io.ajarline.retrieval.model;

/**
 * Where one content item stands after the two ranked lists are merged. It orders the
 * results. It is not evidence, so the Gate does not read it.
 *
 * @param lexicalRank position in the lexical list, starting at 1; null when that list
 *        does not have the item
 * @param semanticRank position in the semantic list, starting at 1; null when that list
 *        does not have the item
 * @param score the reciprocal rank fusion score; it is not scaled
 */
public record FusionRank(Integer lexicalRank, Integer semanticRank, double score) {

    public FusionRank {
        if (lexicalRank == null && semanticRank == null) {
            throw new IllegalArgumentException("A fusion rank needs at least one rank.");
        }
        if (isBelowOne(lexicalRank) || isBelowOne(semanticRank)) {
            throw new IllegalArgumentException("A rank starts at 1.");
        }
        // A NaN value fails the comparison.
        if (!(score > 0) || !Double.isFinite(score)) {
            throw new IllegalArgumentException("The score must be more than zero.");
        }
    }

    private static boolean isBelowOne(Integer rank) {
        return rank != null && rank < 1;
    }
}
