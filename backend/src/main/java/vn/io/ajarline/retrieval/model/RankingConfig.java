package vn.io.ajarline.retrieval.model;

/**
 * The values that rank a merged list again. They belong to the version of
 * {@link RetrievalConfig}, so change that version together with any value.
 *
 * <p>The exact weights keep one order: title, then section, then loose, then alias.
 * A generic term and a match in a code block get nothing.</p>
 *
 * @param minFactor the lowest factor that a score can get
 * @param maxFactor the highest factor that a score can get
 * @param exactTitleWeight typed text with the same letter case in the title
 * @param exactSectionWeight typed text with the same letter case in a heading, a topic
 *        or inline code
 * @param exactLooseWeight typed text with another letter case in one of those four
 *        places, or with the same letter case in the body
 * @param exactAliasWeight text from an alias in one of those four places
 */
public record RankingConfig(
        double minFactor,
        double maxFactor,
        double exactTitleWeight,
        double exactSectionWeight,
        double exactLooseWeight,
        double exactAliasWeight
) {

    public RankingConfig {
        // A NaN value fails every comparison.
        require(minFactor > 0 && minFactor <= 1, "minFactor must be more than 0 and at most 1");
        require(maxFactor >= 1 && Double.isFinite(maxFactor), "maxFactor must be at least 1");
        require(Double.isFinite(exactTitleWeight)
                        && exactTitleWeight > exactSectionWeight
                        && exactSectionWeight > exactLooseWeight
                        && exactLooseWeight > exactAliasWeight
                        && exactAliasWeight > 0,
                "exact weights must go down from title to alias and stay above zero");
    }

    /**
     * Returns the values that the application uses. No value is calibrated yet.
     */
    public static RankingConfig current() {
        return new RankingConfig(0.75, 1.25, 0.10, 0.07, 0.04, 0.02);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException("Invalid ranking config: " + message);
        }
    }
}
