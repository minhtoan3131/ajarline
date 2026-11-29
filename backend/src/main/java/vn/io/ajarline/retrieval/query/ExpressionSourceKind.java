package vn.io.ajarline.retrieval.query;

/**
 * Where an expression was found in one content item.
 *
 * <p>The values go from the most important to the least important. When there are
 * too many expressions, the ones from the last kinds are dropped first. Do not
 * change the order without a reason.</p>
 */
public enum ExpressionSourceKind {
    TITLE,
    HEADING,
    TOPIC,
    INLINE_CODE,
    BODY,
    CODE_BLOCK
}
