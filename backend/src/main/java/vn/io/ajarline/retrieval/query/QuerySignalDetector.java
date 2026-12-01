package vn.io.ajarline.retrieval.query;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Reads the signals of one query. It uses fixed phrase lists and the shape of the query,
 * and no model.
 *
 * <p>Each matched phrase is one signal. An exact lookup is a query with few units that
 * has a technical expression which is not generic. There is one such signal at most.</p>
 */
public final class QuerySignalDetector {

    private final Map<String, QuerySignal.Type> vocabulary;
    private final int exactLookupMaxUnits;
    private final Set<String> genericTechnicalExpressions;

    /**
     * @param learningPhrases normalized phrases; none of them is also a time phrase
     * @param timePhrases normalized phrases
     * @param exactLookupMaxUnits the most units that an exact lookup can have
     * @param genericTechnicalExpressions normalized terms that never make an exact lookup
     */
    public QuerySignalDetector(
            Set<String> learningPhrases,
            Set<String> timePhrases,
            int exactLookupMaxUnits,
            Set<String> genericTechnicalExpressions) {
        Map<String, QuerySignal.Type> types = new HashMap<>();
        learningPhrases.forEach(phrase -> types.put(phrase, QuerySignal.Type.LEARNING));
        timePhrases.forEach(phrase -> types.put(phrase, QuerySignal.Type.TIME));
        this.vocabulary = Map.copyOf(types);
        this.exactLookupMaxUnits = exactLookupMaxUnits;
        this.genericTechnicalExpressions = Set.copyOf(genericTechnicalExpressions);
    }

    List<QuerySignal> detect(
            String normalized,
            List<QueryWord> words,
            List<QueryUnit> units,
            List<TechnicalExpression> technicalExpressions) {
        Stream<QuerySignal> phrases = PhraseMatcher
                .longestMatches(normalized, words, vocabulary)
                .stream()
                .map(match -> new QuerySignal(match.value(), match.phrase()));
        Stream<QuerySignal> lookup = units.size() > exactLookupMaxUnits
                ? Stream.empty()
                : technicalExpressions.stream()
                        .filter(expression -> !genericTechnicalExpressions
                                .contains(expression.caseFolded()))
                        .limit(1)
                        .map(expression -> new QuerySignal(
                                QuerySignal.Type.EXACT_LOOKUP, expression.surface()));
        return Stream.concat(phrases, lookup).toList();
    }
}
