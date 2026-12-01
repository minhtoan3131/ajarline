package vn.io.ajarline.retrieval.model;

/**
 * What one ranking rule adds to the factor of one candidate.
 *
 * @param value more than zero moves the candidate up, less than zero moves it down
 * @param evidence a short text for the trace; it holds no body text
 */
public record Adjustment(RankingRuleName rule, double value, String evidence) {

    public Adjustment {
        if (rule == null) {
            throw new IllegalArgumentException("An adjustment needs its rule.");
        }
        // A rule that changes nothing returns no adjustment.
        if (value == 0 || !Double.isFinite(value)) {
            throw new IllegalArgumentException("The value must be a number other than zero.");
        }
        if (evidence == null || evidence.isBlank()) {
            throw new IllegalArgumentException("An adjustment needs its evidence.");
        }
    }
}
