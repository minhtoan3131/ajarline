package vn.io.ajarline.retrieval.query;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Expands the query with expressions of the same Concept.
 *
 * <p>A phrase is a run of words next to each other. It matches when its normalized text
 * is a Concept expression; accents must be the same. Longer phrases are taken first and
 * phrases never share a word.</p>
 *
 * <p>A matched phrase expands only when exactly one Concept has it and it allows
 * automatic expansion. The result is one step only: a new text is never expanded again.</p>
 */
public final class AliasExpander {

    public List<AliasExpansion> expand(QueryAnalysis analysis, AliasVocabulary vocabulary) {
        Map<String, List<Owner>> owners = ownersByText(vocabulary);
        List<QueryWord> words = analysis.words();
        BitSet claimed = new BitSet(words.size());
        Set<AliasExpansion> expansions = new LinkedHashSet<>();
        for (int length = words.size(); length > 0; length--) {
            for (int first = 0; first + length <= words.size(); first++) {
                int end = first + length;
                if (!claimed.get(first, end).isEmpty()) {
                    continue;
                }
                String phrase = analysis.normalized()
                        .substring(words.get(first).start(), words.get(end - 1).end());
                List<Owner> found = owners.getOrDefault(
                        ExpressionNormalizer.normalize(phrase), List.of());
                if (!found.isEmpty()) {
                    // A known phrase keeps its words, also when it may not expand.
                    claimed.set(first, end);
                    expansions.addAll(
                            expansionsOf(phrase, words.subList(first, end), found));
                }
            }
        }
        return List.copyOf(expansions);
    }

    private static Map<String, List<Owner>> ownersByText(AliasVocabulary vocabulary) {
        Map<String, List<Owner>> owners = new HashMap<>();
        for (AliasVocabulary.Concept concept : vocabulary.concepts()) {
            for (AliasVocabulary.Expression expression : concept.expressions()) {
                owners.computeIfAbsent(expression.normalized(), text -> new ArrayList<>())
                        .add(new Owner(concept, expression));
            }
        }
        return owners;
    }

    private static List<AliasExpansion> expansionsOf(
            String phrase, List<QueryWord> words, List<Owner> owners) {
        // With two Concepts, the meaning is not clear, so nothing is guessed.
        if (owners.size() != 1 || !owners.getFirst().expression().autoExpand()) {
            return List.of();
        }
        Owner owner = owners.getFirst();
        Set<Integer> units = QueryWord.unitsOf(words);
        return owner.concept().expressions().stream()
                .filter(other -> !other.normalized().equals(owner.expression().normalized()))
                .map(other -> new AliasExpansion(
                        phrase, units, other.text(), owner.concept().id()))
                .toList();
    }

    private record Owner(AliasVocabulary.Concept concept, AliasVocabulary.Expression expression) {
    }
}
