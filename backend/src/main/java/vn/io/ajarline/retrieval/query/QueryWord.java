package vn.io.ajarline.retrieval.query;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * One word of a query, at its place in the normalized text. A word may repeat.
 *
 * @param start the index of the first character in the normalized query
 * @param end the index after the last character
 * @param unitIndexes the unit of this word; empty for a low-information word
 */
public record QueryWord(String text, int start, int end, Set<Integer> unitIndexes) {

    public QueryWord {
        unitIndexes = Set.copyOf(unitIndexes);
    }

    static Set<Integer> unitsOf(List<QueryWord> words) {
        return words.stream()
                .flatMap(word -> word.unitIndexes().stream())
                .collect(Collectors.toUnmodifiableSet());
    }
}
