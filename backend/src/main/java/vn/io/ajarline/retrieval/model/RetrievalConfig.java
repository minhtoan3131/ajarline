package vn.io.ajarline.retrieval.model;

import vn.io.ajarline.retrieval.query.ExpressionNormalizer;

import java.util.Set;

/**
 * The tuning values of retrieval. One version names the whole set.
 *
 * <p>The values live in code, so no environment variable can change them. Change
 * {@link #VERSION} together with any value, so a trace tells which set it used.</p>
 *
 * @param lexicalCandidateLimit how many ranked lexical candidates reach the Gate
 * @param lexicalQualityThreshold the smallest share of matched query units that passes
 * @param semanticCandidateLimit how many content items of the semantic search reach
 *        the Gate; it does not count passages
 * @param semanticSimilarityThreshold the smallest similarity of the best passage that
 *        passes
 * @param lowInformationWords words that do not count as a query unit
 * @param genericTechnicalExpressions technical terms too common to pass on an exact match
 */
public record RetrievalConfig(
        String version,
        int lexicalCandidateLimit,
        double lexicalQualityThreshold,
        int semanticCandidateLimit,
        double semanticSimilarityThreshold,
        Set<String> lowInformationWords,
        Set<String> genericTechnicalExpressions
) {

    /** No value in this set is calibrated yet. */
    public static final String VERSION = "m1-uncalibrated-2";

    // Measured by hand on a few text pairs. Not calibrated.
    // Measure again when the model or its revision changes.
    private static final double STARTING_SEMANTIC_THRESHOLD = 0.78;

    public RetrievalConfig {
        require(version != null && !version.isBlank(), "version must not be blank");
        require(lexicalCandidateLimit > 0, "lexicalCandidateLimit must be more than zero");
        // A NaN value fails both comparisons.
        require(lexicalQualityThreshold > 0 && lexicalQualityThreshold <= 1,
                "lexicalQualityThreshold must be more than 0 and at most 1");
        require(semanticCandidateLimit > 0, "semanticCandidateLimit must be more than zero");
        require(semanticSimilarityThreshold > 0 && semanticSimilarityThreshold <= 1,
                "semanticSimilarityThreshold must be more than 0 and at most 1");
        lowInformationWords = normalizedWords(lowInformationWords, "lowInformationWords");
        genericTechnicalExpressions = normalizedWords(
                genericTechnicalExpressions, "genericTechnicalExpressions");
    }

    /**
     * Returns the values that the application uses.
     */
    public static RetrievalConfig current() {
        return new RetrievalConfig(
                VERSION,
                50,
                0.5,
                50,
                STARTING_SEMANTIC_THRESHOLD,
                // Some English words such as "in" or "to" are real Vietnamese words.
                Set.of(
                        "là", "gì", "của", "và", "các", "những", "một", "cho", "về", "với",
                        "trong", "thì", "mà", "thế", "nào", "sao", "như", "hay", "hoặc",
                        "khi", "để",
                        "the", "a", "of", "and", "or", "for", "with", "is", "are", "what",
                        "how", "why"),
                Set.of("java", "sql", "http", "string", "list", "map"));
    }

    /**
     * A word that is not normalized never matches, so it is a mistake in the config.
     */
    private static Set<String> normalizedWords(Set<String> words, String name) {
        require(words != null && words.stream().allMatch(RetrievalConfig::isNormalized),
                name + " must contain only normalized words");
        return Set.copyOf(words);
    }

    private static boolean isNormalized(String word) {
        return word != null
                && !word.isBlank()
                && word.equals(ExpressionNormalizer.normalize(word));
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException("Invalid retrieval config: " + message);
        }
    }
}
