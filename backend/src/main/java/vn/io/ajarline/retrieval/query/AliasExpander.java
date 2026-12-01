package vn.io.ajarline.retrieval.query;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Expands the query with expressions of the same Concept.
 *
 * <p>{@link PhraseMatcher} finds the phrases of the query that are a Concept
 * expression. A known phrase keeps its words, also when it may not expand.</p>
 *
 * <p>A matched phrase expands only when exactly one Concept has it and it allows
 * automatic expansion. The result is one step only: a new text is never expanded again.</p>
 */
public final class AliasExpander {

    public List<AliasExpansion> expand(QueryAnalysis analysis, AliasVocabulary vocabulary) {
        return PhraseMatcher
                .longestMatches(
                        analysis.normalized(), analysis.words(), ownersByText(vocabulary))
                .stream()
                .flatMap(match -> expansionsOf(match).stream())
                .distinct()
                .toList();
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

    private static List<AliasExpansion> expansionsOf(PhraseMatch<List<Owner>> match) {
        List<Owner> owners = match.value();
        // With two Concepts, the meaning is not clear, so nothing is guessed.
        if (owners.size() != 1 || !owners.getFirst().expression().autoExpand()) {
            return List.of();
        }
        Owner owner = owners.getFirst();
        Set<Integer> units = QueryWord.unitsOf(match.words());
        return owner.concept().expressions().stream()
                .filter(other -> !other.normalized().equals(owner.expression().normalized()))
                .map(other -> new AliasExpansion(
                        match.phrase(), units, other.text(), owner.concept().id()))
                .toList();
    }

    private record Owner(AliasVocabulary.Concept concept, AliasVocabulary.Expression expression) {
    }
}
