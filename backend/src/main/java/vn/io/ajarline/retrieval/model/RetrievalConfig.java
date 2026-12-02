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
 * @param rrfK the constant of reciprocal rank fusion; a larger value makes the first
 *        ranks count less
 * @param lexicalRrfWeight how much the lexical rank counts in the fusion
 * @param semanticRrfWeight how much the semantic rank counts in the fusion
 * @param combinedLexicalFloor the smallest lexical quality of the combined route
 * @param combinedSemanticFloor the smallest similarity of the combined route
 * @param combinedThreshold the smallest combined strength that passes
 * @param semanticMinSpread the smallest gap between the best and the tenth similarity;
 *        a smaller gap switches off the semantic routes for the whole query, and 0 never does
 * @param lowInformationWords words that do not count as a query unit
 * @param genericTechnicalExpressions technical terms too common to pass on an exact match
 * @param ranking the values that rank a merged list again
 */
public record RetrievalConfig(
        String version,
        int lexicalCandidateLimit,
        double lexicalQualityThreshold,
        int semanticCandidateLimit,
        double semanticSimilarityThreshold,
        int rrfK,
        double lexicalRrfWeight,
        double semanticRrfWeight,
        double combinedLexicalFloor,
        double combinedSemanticFloor,
        double combinedThreshold,
        double semanticMinSpread,
        Set<String> lowInformationWords,
        Set<String> genericTechnicalExpressions,
        RankingConfig ranking
) {

    /** The values were measured on the evaluation dataset. */
    public static final String VERSION = "m1-2";

    // Calibrated on the evaluation dataset.
    // Measure again when the model or its revision changes.
    private static final double SEMANTIC_THRESHOLD = 0.82;

    // Below the semantic threshold. Calibrated together with it.
    private static final double COMBINED_SEMANTIC_FLOOR = 0.80;

    private static final int RRF_K = 60;

    // Between the largest spread of a query with no answer (0.0149) and the smallest
    // spread of a query with an answer (0.0184) on the TUNE split. Zero switches the rule off.
    private static final double SEMANTIC_MIN_SPREAD = 0.016;

    public RetrievalConfig {
        require(version != null && !version.isBlank(), "version must not be blank");
        require(lexicalCandidateLimit > 0, "lexicalCandidateLimit must be more than zero");
        // A NaN value fails both comparisons.
        require(lexicalQualityThreshold > 0 && lexicalQualityThreshold <= 1,
                "lexicalQualityThreshold must be more than 0 and at most 1");
        require(semanticCandidateLimit > 0, "semanticCandidateLimit must be more than zero");
        require(semanticSimilarityThreshold > 0 && semanticSimilarityThreshold <= 1,
                "semanticSimilarityThreshold must be more than 0 and at most 1");
        require(rrfK > 0, "rrfK must be more than zero");
        require(isPositive(lexicalRrfWeight), "lexicalRrfWeight must be more than zero");
        require(isPositive(semanticRrfWeight), "semanticRrfWeight must be more than zero");
        // A floor is lower than its threshold. The Gate also divides by the difference.
        require(combinedLexicalFloor > 0 && combinedLexicalFloor < lexicalQualityThreshold,
                "combinedLexicalFloor must be between 0 and lexicalQualityThreshold");
        require(combinedSemanticFloor > 0
                        && combinedSemanticFloor < semanticSimilarityThreshold,
                "combinedSemanticFloor must be between 0 and semanticSimilarityThreshold");
        require(combinedThreshold > 0 && combinedThreshold <= 1,
                "combinedThreshold must be more than 0 and at most 1");
        require(semanticMinSpread >= 0 && semanticMinSpread < 1,
                "semanticMinSpread must be at least 0 and less than 1");
        lowInformationWords = normalizedWords(lowInformationWords, "lowInformationWords");
        genericTechnicalExpressions = normalizedWords(
                genericTechnicalExpressions, "genericTechnicalExpressions");
        require(ranking != null, "ranking must not be missing");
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
                SEMANTIC_THRESHOLD,
                RRF_K,
                1.0,
                1.0,
                0.3,
                COMBINED_SEMANTIC_FLOOR,
                0.5,
                SEMANTIC_MIN_SPREAD,
                // Some English words such as "in" or "to" are real Vietnamese words.
                Set.of(
                        "là", "gì", "của", "và", "các", "những", "một", "cho", "về", "với",
                        "trong", "thì", "mà", "thế", "nào", "sao", "như", "hay", "hoặc",
                        "khi", "để",
                        "bằng", "từ", "ra", "vào", "có", "được", "không", "đã", "sẽ",
                        "đang", "cũng",
                        "the", "a", "of", "and", "or", "for", "with", "is", "are", "what",
                        "how", "why"),
                Set.of("java", "sql", "http", "string", "list", "map", "api"),
                RankingConfig.current());
    }

    private static boolean isPositive(double value) {
        return value > 0 && Double.isFinite(value);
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
