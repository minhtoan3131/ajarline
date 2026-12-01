package vn.io.ajarline.retrieval.model;

/**
 * Which rule moved a candidate.
 */
public enum RankingRuleName {
    /** The strength of the best exact match. */
    EXACT_EVIDENCE,
    /** A starting point of learning, for a query that asks to learn. */
    LEARNING,
    /** The age of the item, for a query that asks for something new. */
    FRESHNESS,
    /** The exact match counts again, for an exact lookup. */
    EXACT_LOOKUP
}
