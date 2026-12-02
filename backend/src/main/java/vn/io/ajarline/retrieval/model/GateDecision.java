package vn.io.ajarline.retrieval.model;

import java.util.Set;

/**
 * Whether a candidate has enough evidence to be shown.
 *
 * @param routes every route that the candidate satisfies; empty means it fails
 * @param combinedStrength how strong both kinds of evidence are together, from 0 to 1;
 *        null when the candidate does not have both kinds
 */
public record GateDecision(
        RetrievalCandidate candidate,
        Set<Route> routes,
        Reason reason,
        Double combinedStrength) {

    public enum Route {
        STRONG_EXACT,
        LEXICAL,
        SEMANTIC,
        COMBINED
    }

    public enum Reason {
        PASSED,
        NO_MEANINGFUL_UNIT,
        LOW_LEXICAL_QUALITY,
        LOW_SEMANTIC_SIMILARITY,
        LOW_COMBINED_EVIDENCE,
        LOW_SEMANTIC_SPREAD
    }

    public GateDecision {
        routes = Set.copyOf(routes);
        boolean hasBoth = candidate.lexical() != null && candidate.semantic() != null;
        if (hasBoth != (combinedStrength != null)) {
            throw new IllegalArgumentException(
                    "A strength exists exactly when both kinds of evidence exist.");
        }
        // A NaN value fails both comparisons.
        if (combinedStrength != null
                && !(combinedStrength >= 0 && combinedStrength <= 1)) {
            throw new IllegalArgumentException("The strength must be from 0 to 1.");
        }
    }

    public boolean passed() {
        return !routes.isEmpty();
    }
}
