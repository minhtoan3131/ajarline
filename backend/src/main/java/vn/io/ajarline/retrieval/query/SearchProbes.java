package vn.io.ajarline.retrieval.query;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Everything that one search looks up in the index.
 *
 * <p>A name whose mark is part of it, such as {@code C++}, {@code C#} or {@code .NET},
 * goes to the exact lookups only. Full text search drops the mark and would match
 * {@code C}.</p>
 */
public record SearchProbes(List<FtsProbe> ftsProbes, List<ExactLookup> exactLookups) {

    // A final "++" or "#" after a name, or a "." that starts a name.
    private static final Pattern SYMBOL_NAME = Pattern.compile(
            "[\\p{L}\\p{M}\\p{N}](?:\\+\\+|#)(?![\\p{L}\\p{N}])"
                    + "|(?<![\\p{L}\\p{M}\\p{N}.])\\.\\p{L}");

    public SearchProbes {
        ftsProbes = List.copyOf(ftsProbes);
        exactLookups = List.copyOf(exactLookups);
    }

    public static SearchProbes from(QueryAnalysis analysis, List<AliasExpansion> expansions) {
        if (!analysis.hasWords()) {
            return new SearchProbes(List.of(), List.of());
        }
        return new SearchProbes(
                ftsProbesOf(analysis, expansions), exactLookupsOf(analysis, expansions));
    }

    private static List<FtsProbe> ftsProbesOf(
            QueryAnalysis analysis, List<AliasExpansion> expansions) {
        Stream<FtsProbe> units = analysis.units().stream()
                .map(unit -> new FtsProbe(
                        unit.text(), Set.of(unit.index()), FtsProbe.Type.UNIT));
        Stream<FtsProbe> phrases = analysis.quotedPhrases().stream()
                .map(phrase -> new FtsProbe(
                        phrase.text(), phrase.unitIndexes(), FtsProbe.Type.QUOTED_PHRASE));
        Stream<FtsProbe> aliases = expansions.stream()
                .map(expansion -> new FtsProbe(
                        expansion.targetText(), expansion.coveredUnits(), FtsProbe.Type.ALIAS));
        return Stream.of(units, phrases, aliases)
                .flatMap(Function.identity())
                .filter(probe -> !SYMBOL_NAME.matcher(probe.text()).find())
                .distinct()
                .toList();
    }

    private static List<ExactLookup> exactLookupsOf(
            QueryAnalysis analysis, List<AliasExpansion> expansions) {
        Map<LookupKey, ExactLookup> lookups = new LinkedHashMap<>();
        analysis.words().forEach(word ->
                add(lookups, word.text(), word.unitIndexes(), false));
        analysis.quotedPhrases().forEach(phrase ->
                add(lookups, phrase.text(), phrase.unitIndexes(), false));
        Set<Integer> allUnits = analysis.units().stream()
                .map(QueryUnit::index)
                .collect(Collectors.toSet());
        add(lookups, analysis.normalized(), allUnits, false);
        expansions.forEach(expansion ->
                add(lookups, expansion.targetText(), expansion.coveredUnits(), true));
        return List.copyOf(lookups.values());
    }

    private static void add(
            Map<LookupKey, ExactLookup> lookups,
            String text,
            Set<Integer> units,
            boolean fromAlias) {
        TechnicalExpression expression = TechnicalExpression.of(text);
        lookups.merge(
                new LookupKey(expression.normalized(), fromAlias),
                new ExactLookup(expression, units, fromAlias),
                (old, added) -> old.alsoCovering(added.coveredUnits()));
    }

    /**
     * One text for full text search.
     *
     * @param coveredUnits the query units that a match of this text proves
     */
    public record FtsProbe(String text, Set<Integer> coveredUnits, Type type) {

        public enum Type {
            UNIT,
            QUOTED_PHRASE,
            ALIAS
        }

        public FtsProbe {
            coveredUnits = Set.copyOf(coveredUnits);
        }

        /** True when the text comes from the query itself. */
        public boolean isTyped() {
            return type != Type.ALIAS;
        }
    }

    /**
     * One expression to find in the stored technical expressions.
     *
     * @param fromAlias true when the text comes from a Concept, not from the query
     */
    public record ExactLookup(
            TechnicalExpression expression, Set<Integer> coveredUnits, boolean fromAlias) {

        public ExactLookup {
            coveredUnits = Set.copyOf(coveredUnits);
        }

        private ExactLookup alsoCovering(Set<Integer> moreUnits) {
            Set<Integer> units = new HashSet<>(coveredUnits);
            units.addAll(moreUnits);
            return new ExactLookup(expression, units, fromAlias);
        }
    }

    private record LookupKey(String normalized, boolean fromAlias) {
    }
}
