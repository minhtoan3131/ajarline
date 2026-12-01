package vn.io.ajarline.retrieval.query;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Map;

/**
 * Finds the phrases of a vocabulary in a query.
 *
 * <p>A phrase is a run of words next to each other. It matches when its normalized text
 * is a key; accents must be the same. Longer phrases are taken first and phrases never
 * share a word.</p>
 */
final class PhraseMatcher {

    private PhraseMatcher() {
    }

    /**
     * Returns the matches, the longest phrases first. Phrases of one length keep the
     * query order.
     *
     * @param vocabulary keys come from {@link ExpressionNormalizer#normalize(String)}
     */
    static <T> List<PhraseMatch<T>> longestMatches(
            String normalized, List<QueryWord> words, Map<String, T> vocabulary) {
        BitSet claimed = new BitSet(words.size());
        List<PhraseMatch<T>> matches = new ArrayList<>();
        for (int length = words.size(); length > 0; length--) {
            for (int first = 0; first + length <= words.size(); first++) {
                int end = first + length;
                if (!claimed.get(first, end).isEmpty()) {
                    continue;
                }
                String phrase = normalized.substring(
                        words.get(first).start(), words.get(end - 1).end());
                T value = vocabulary.get(ExpressionNormalizer.normalize(phrase));
                if (value != null) {
                    claimed.set(first, end);
                    matches.add(new PhraseMatch<>(phrase, words.subList(first, end), value));
                }
            }
        }
        return List.copyOf(matches);
    }
}
