package vn.io.ajarline.retrieval.model;

import vn.io.ajarline.retrieval.query.ExpressionNormalizer;

import java.time.Duration;
import java.util.Collections;
import java.util.Set;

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
 * @param learningSeriesWeight a Series, when the query asks to learn
 * @param learningFirstModuleWeight the first public Module of a Series
 * @param learningFirstArticleWeight the first public Article of a Module
 * @param timeWeight a News item of age zero, when the query asks for something new
 * @param timeHalfLife the age at which the time adjustment is half of the weight
 * @param learningPhrases normalized phrases that ask to learn
 * @param timePhrases normalized phrases that ask for something new
 * @param exactLookupMaxUnits the most query units that an exact lookup can have
 */
public record RankingConfig(
        double minFactor,
        double maxFactor,
        double exactTitleWeight,
        double exactSectionWeight,
        double exactLooseWeight,
        double exactAliasWeight,
        double learningSeriesWeight,
        double learningFirstModuleWeight,
        double learningFirstArticleWeight,
        double timeWeight,
        Duration timeHalfLife,
        Set<String> learningPhrases,
        Set<String> timePhrases,
        int exactLookupMaxUnits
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
        require(isNotNegative(learningSeriesWeight)
                        && isNotNegative(learningFirstModuleWeight)
                        && isNotNegative(learningFirstArticleWeight)
                        && isNotNegative(timeWeight),
                "learning and time weights must not be negative");
        require(timeHalfLife != null && timeHalfLife.isPositive(),
                "timeHalfLife must be more than zero");
        learningPhrases = normalizedPhrases(learningPhrases, "learningPhrases");
        timePhrases = normalizedPhrases(timePhrases, "timePhrases");
        require(Collections.disjoint(learningPhrases, timePhrases),
                "a phrase must not be in both phrase lists");
        require(exactLookupMaxUnits >= 1, "exactLookupMaxUnits must be at least 1");
    }

    /**
     * Returns the values that the application uses. No value is calibrated yet.
     */
    public static RankingConfig current() {
        return new RankingConfig(
                0.75,
                1.25,
                0.10,
                0.07,
                0.04,
                0.02,
                0.10,
                0.08,
                0.05,
                0.15,
                Duration.ofDays(30),
                Set.of(
                        "học", "bắt đầu", "từ đầu", "cơ bản", "nhập môn", "người mới",
                        "mới bắt đầu", "mới học", "beginner", "getting started"),
                Set.of(
                        "mới nhất", "mới", "vừa phát hành", "cập nhật", "phiên bản",
                        "release", "latest", "version"),
                3);
    }

    private static boolean isNotNegative(double value) {
        return value >= 0 && Double.isFinite(value);
    }

    /**
     * A phrase that is not normalized never matches, so it is a mistake in the config.
     */
    private static Set<String> normalizedPhrases(Set<String> phrases, String name) {
        require(phrases != null
                        && !phrases.isEmpty()
                        && phrases.stream().allMatch(RankingConfig::isNormalized),
                name + " must contain only normalized phrases and must not be empty");
        return Set.copyOf(phrases);
    }

    private static boolean isNormalized(String phrase) {
        return phrase != null
                && !phrase.isBlank()
                && phrase.equals(ExpressionNormalizer.normalize(phrase));
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException("Invalid ranking config: " + message);
        }
    }
}
