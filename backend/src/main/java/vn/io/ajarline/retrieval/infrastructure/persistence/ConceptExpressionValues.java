package vn.io.ajarline.retrieval.infrastructure.persistence;

/**
 * The stored values of one Concept expression.
 *
 * <p>The entities take these values, not the input types of a use case, so this package does
 * not depend on {@code retrieval.application}. The caller has already checked them.</p>
 *
 * @param normalizedExpression the text that identifies the expression inside its Concept
 * @param languageHint null or one allowed value
 */
public record ConceptExpressionValues(
        String expression,
        String normalizedExpression,
        String languageHint,
        boolean autoExpand
) {
}
