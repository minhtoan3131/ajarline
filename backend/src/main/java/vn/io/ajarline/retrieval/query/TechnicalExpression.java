package vn.io.ajarline.retrieval.query;

/**
 * Holds the three forms of one technical expression.
 *
 * <p>Create values with {@link #of(String)} only, so index and search compute the
 * forms in the same way.</p>
 *
 * @param surface the text as written
 * @param normalized the normalized text with the original letter case
 * @param caseFolded the normalized text in lowercase
 */
public record TechnicalExpression(String surface, String normalized, String caseFolded) {

    public static TechnicalExpression of(String surface) {
        return new TechnicalExpression(
                surface,
                ExpressionNormalizer.normalizeKeepingCase(surface),
                ExpressionNormalizer.normalize(surface));
    }
}
