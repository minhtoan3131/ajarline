package vn.io.ajarline.retrieval.query;

import java.util.Set;
import java.util.UUID;

/**
 * Another way to say a part of the query, taken from one Concept.
 *
 * @param sourceText the words of the query that matched the Concept
 * @param coveredUnits the units of those words
 * @param targetText the other expression to search for
 */
public record AliasExpansion(
        String sourceText,
        Set<Integer> coveredUnits,
        String targetText,
        UUID conceptId
) {

    public AliasExpansion {
        coveredUnits = Set.copyOf(coveredUnits);
    }
}
