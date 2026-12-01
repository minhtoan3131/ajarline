package vn.io.ajarline.retrieval.contract;

/**
 * Which way one search finds its candidates.
 */
public enum SearchPolicy {
    /** By simple word matching. It is only for comparison and public search never runs it. */
    S0,
    /** By the words of the query. */
    S1,
    /** By the meaning of the query. */
    S2,
    /** By both, merged into one ranked list. */
    S3,
    /** As S3, then ranked again by the strength of exact matches. */
    S4,
    /** As S4, and also ranked by what the query asks for. */
    S5
}
