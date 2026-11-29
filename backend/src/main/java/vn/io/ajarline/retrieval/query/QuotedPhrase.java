package vn.io.ajarline.retrieval.query;

import java.util.Set;

/**
 * The text between a pair of double quotes.
 *
 * @param unitIndexes the units of the words inside the quotes
 */
public record QuotedPhrase(String text, Set<Integer> unitIndexes) {

    public QuotedPhrase {
        unitIndexes = Set.copyOf(unitIndexes);
    }
}
