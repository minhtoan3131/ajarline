package vn.io.ajarline.retrieval.model;

import java.util.Set;

/**
 * Whether a candidate has enough evidence to be shown.
 *
 * @param routes every route that the candidate satisfies; empty means it fails
 */
public record GateDecision(RetrievalCandidate candidate, Set<Route> routes, Reason reason) {

    public enum Route {
        STRONG_EXACT,
        LEXICAL,
        SEMANTIC
    }

    public enum Reason {
        PASSED,
        NO_MEANINGFUL_UNIT,
        LOW_LEXICAL_QUALITY,
        LOW_SEMANTIC_SIMILARITY
    }

    public GateDecision {
        routes = Set.copyOf(routes);
    }

    public boolean passed() {
        return !routes.isEmpty();
    }
}
