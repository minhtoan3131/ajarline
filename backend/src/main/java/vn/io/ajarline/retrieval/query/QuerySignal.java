package vn.io.ajarline.retrieval.query;

/**
 * Something that the query asks for, apart from its words. A signal can only change the
 * order of results.
 *
 * @param phrase the part of the normalized query that gave this signal
 */
public record QuerySignal(Type type, String phrase) {

    public QuerySignal {
        if (type == null) {
            throw new IllegalArgumentException("A signal needs its type.");
        }
        if (phrase == null || phrase.isBlank()) {
            throw new IllegalArgumentException("A signal needs its phrase.");
        }
    }

    public enum Type {
        /** The reader wants to start learning. */
        LEARNING,
        /** The reader wants something new. */
        TIME,
        /** A short query that looks up one technical expression. */
        EXACT_LOOKUP
    }
}
