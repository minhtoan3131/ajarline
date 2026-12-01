package vn.io.ajarline.retrieval.query;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Reads a query one time and splits it into words, units, quoted phrases and technical
 * expressions.
 *
 * <p>Technical expressions are found first, while the punctuation is still there. A
 * query has no operators: words such as AND are normal words.</p>
 */
public final class QueryAnalyzer {

    private static final Pattern WHITE_SPACE =
            Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);
    // The normalized query has single spaces only.
    private static final Pattern CHUNK = Pattern.compile("[^ ]+");
    // A number such as 18.6 stays whole. A word keeps a leading "." and a final "++" or "#".
    private static final Pattern NATURAL_WORD = Pattern.compile(
            "\\p{N}+(?:[./]\\p{N}+)+"
                    + "|(?:(?<![\\p{L}\\p{M}\\p{N}.])\\.)?[\\p{L}\\p{M}\\p{N}]+"
                    + "(?:(?:\\+\\+|#)(?![\\p{L}\\p{N}]))?");
    private static final Pattern QUOTED = Pattern.compile("\"([^\"]*)\"|“([^”]*)”");

    private final TechnicalExpressionExtractor extractor;
    private final Set<String> lowInformationWords;
    private final QuerySignalDetector signalDetector;

    public QueryAnalyzer(
            TechnicalExpressionExtractor extractor,
            Set<String> lowInformationWords,
            QuerySignalDetector signalDetector) {
        this.extractor = extractor;
        this.lowInformationWords = Set.copyOf(lowInformationWords);
        this.signalDetector = signalDetector;
    }

    public QueryAnalysis analyze(String query) {
        String normalized = normalize(query);
        List<QueryWord> words = new ArrayList<>();
        // The maps keep the query order.
        Map<String, QueryUnit> units = new LinkedHashMap<>();
        Map<String, TechnicalExpression> technical = new LinkedHashMap<>();
        for (MatchResult chunk : CHUNK.matcher(normalized).results().toList()) {
            // A chunk has no space, so it gives one expression at most.
            List<TechnicalExpression> found = extractor.fromText(chunk.group());
            if (found.isEmpty()) {
                for (MatchResult match : NATURAL_WORD.matcher(chunk.group()).results().toList()) {
                    words.add(word(match.group(), chunk.start() + match.start(),
                            QueryUnit.Kind.NATURAL, units));
                }
            } else {
                TechnicalExpression expression = found.getFirst();
                technical.putIfAbsent(expression.normalized(), expression);
                int start = chunk.start() + chunk.group().indexOf(expression.surface());
                words.add(word(expression.surface(), start, QueryUnit.Kind.TECHNICAL, units));
            }
        }
        List<QueryUnit> orderedUnits = List.copyOf(units.values());
        List<TechnicalExpression> expressions = List.copyOf(technical.values());
        return new QueryAnalysis(
                query,
                normalized,
                words,
                orderedUnits,
                quotedPhrases(normalized, words),
                expressions,
                signalDetector.detect(normalized, words, orderedUnits, expressions));
    }

    private static String normalize(String query) {
        String composed = Normalizer.normalize(query, Normalizer.Form.NFC);
        return WHITE_SPACE.matcher(composed).replaceAll(" ").strip();
    }

    /**
     * Creates one word and adds its unit when the unit is new. A technical expression
     * is never dropped as a low-information word.
     */
    private QueryWord word(
            String text, int start, QueryUnit.Kind kind, Map<String, QueryUnit> units) {
        String key = ExpressionNormalizer.normalize(text);
        boolean isLowInformation =
                kind == QueryUnit.Kind.NATURAL && lowInformationWords.contains(key);
        Set<Integer> unitIndexes = isLowInformation
                ? Set.of()
                : Set.of(units
                        .computeIfAbsent(key, ignored -> new QueryUnit(units.size(), text, kind))
                        .index());
        return new QueryWord(text, start, start + text.length(), unitIndexes);
    }

    private static List<QuotedPhrase> quotedPhrases(String normalized, List<QueryWord> words) {
        Map<String, QuotedPhrase> phrases = new LinkedHashMap<>();
        for (MatchResult match : QUOTED.matcher(normalized).results().toList()) {
            // Group 1 is for straight quotes, group 2 for curly quotes.
            int group = match.group(1) != null ? 1 : 2;
            List<QueryWord> inside = words.stream()
                    .filter(word -> word.start() >= match.start(group)
                            && word.end() <= match.end(group))
                    .toList();
            if (!inside.isEmpty()) {
                String text = match.group(group).strip();
                phrases.putIfAbsent(
                        ExpressionNormalizer.normalize(text),
                        new QuotedPhrase(text, QueryWord.unitsOf(inside)));
            }
        }
        return List.copyOf(phrases.values());
    }
}
