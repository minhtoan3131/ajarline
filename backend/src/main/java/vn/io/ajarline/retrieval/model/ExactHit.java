package vn.io.ajarline.retrieval.model;

import vn.io.ajarline.retrieval.query.ExpressionSourceKind;
import vn.io.ajarline.retrieval.query.SearchProbes;

import java.util.UUID;

/**
 * One stored expression of a content item that equals a lookup when case is ignored.
 *
 * @param normalized the stored text with its letter case
 * @param caseFolded the stored text in lowercase
 */
public record ExactHit(
        UUID contentId,
        SearchProbes.ExactLookup lookup,
        String normalized,
        String caseFolded,
        ExpressionSourceKind sourceKind
) {

    public boolean isSameCase() {
        return lookup.expression().normalized().equals(normalized);
    }
}
