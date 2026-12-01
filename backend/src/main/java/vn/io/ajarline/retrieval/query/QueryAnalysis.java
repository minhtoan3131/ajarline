package vn.io.ajarline.retrieval.query;

import java.util.List;

/**
 * The one reading of a query. Every later step uses it and never reads the raw text again.
 *
 * @param raw the query as the caller gave it
 * @param normalized the query in NFC with single spaces; punctuation stays
 * @param words every word in query order, with repeats and low-information words
 * @param units the different meaningful units, in query order
 * @param technicalExpressions the different technical expressions; letter case matters
 * @param signals what the query asks for; they never change the units
 */
public record QueryAnalysis(
        String raw,
        String normalized,
        List<QueryWord> words,
        List<QueryUnit> units,
        List<QuotedPhrase> quotedPhrases,
        List<TechnicalExpression> technicalExpressions,
        List<QuerySignal> signals
) {

    public QueryAnalysis {
        words = List.copyOf(words);
        units = List.copyOf(units);
        quotedPhrases = List.copyOf(quotedPhrases);
        technicalExpressions = List.copyOf(technicalExpressions);
        signals = List.copyOf(signals);
    }

    /**
     * False when the query has punctuation only. Then there is nothing to look up.
     */
    public boolean hasWords() {
        return !words.isEmpty();
    }

    public boolean hasSignal(QuerySignal.Type type) {
        return signals.stream().anyMatch(signal -> signal.type() == type);
    }
}
