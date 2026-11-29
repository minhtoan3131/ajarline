package vn.io.ajarline.retrieval.projection;

import vn.io.ajarline.retrieval.query.ExpressionSourceKind;
import vn.io.ajarline.retrieval.query.TechnicalExpression;

/**
 * One expression of one content item.
 *
 * @param ordinal the position in the expression list of the item, starting at 0
 */
public record EntityExpression(
        TechnicalExpression expression,
        ExpressionSourceKind sourceKind,
        int ordinal
) {
}
