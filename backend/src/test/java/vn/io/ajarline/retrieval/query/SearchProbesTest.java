package vn.io.ajarline.retrieval.query;

import org.junit.jupiter.api.Test;
import vn.io.ajarline.retrieval.model.RetrievalConfig;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class SearchProbesTest {

    private final QueryAnalyzer analyzer = new QueryAnalyzer(
            new TechnicalExpressionExtractor(),
            RetrievalConfig.current().lowInformationWords());

    @Test
    void from_ShouldReturnNothing_WhenQueryHasNoWord() {
        SearchProbes probes = probes("?!");

        assertThat(probes.ftsProbes()).isEmpty();
        assertThat(probes.exactLookups()).isEmpty();
    }

    @Test
    void from_ShouldLookUpWordsPhrasesAndWholeQuery_WhenQueryHasQuotes() {
        SearchProbes probes = probes("\"HTTP 409\" trylock");

        assertThat(probes.exactLookups())
                .extracting(lookup -> lookup.expression().caseFolded())
                .containsExactly(
                        "http", "409", "trylock", "http 409", "\"http 409\" trylock");
        assertThat(probes.ftsProbes())
                .extracting(SearchProbes.FtsProbe::text, SearchProbes.FtsProbe::coveredUnits)
                .containsExactly(
                        tuple("HTTP", Set.of(0)),
                        tuple("409", Set.of(1)),
                        tuple("trylock", Set.of(2)),
                        tuple("HTTP 409", Set.of(0, 1)));
    }

    @Test
    void from_ShouldKeepExactLookups_WhenEveryWordHasLittleInformation() {
        SearchProbes probes = probes("là gì");

        assertThat(probes.ftsProbes()).isEmpty();
        assertThat(probes.exactLookups())
                .extracting(lookup -> lookup.expression().surface())
                .containsExactly("là", "gì", "là gì");
    }

    @Test
    void from_ShouldUseExactOnly_WhenMarkIsPartOfTheName() {
        SearchProbes probes = probes("C++ C# .NET sleep");

        assertThat(probes.ftsProbes()).extracting(SearchProbes.FtsProbe::text)
                .containsExactly("sleep");
        assertThat(probes.exactLookups())
                .extracting(lookup -> lookup.expression().caseFolded())
                .contains("c++", "c#", ".net");
    }

    @Test
    void from_ShouldSkipPhraseProbe_WhenPhraseHasSymbolName() {
        SearchProbes probes = probes("\"học C++\"");

        assertThat(probes.ftsProbes()).extracting(SearchProbes.FtsProbe::text)
                .containsExactly("học");
    }

    @Test
    void from_ShouldMergeLookup_WhenWordIsTheWholeQuery() {
        SearchProbes probes = probes("Spring");

        assertThat(probes.exactLookups()).singleElement().satisfies(lookup -> {
            assertThat(lookup.coveredUnits()).containsExactly(0);
            assertThat(lookup.fromAlias()).isFalse();
        });
    }

    @Test
    void from_ShouldMarkAliasProbes_WhenQueryIsExpanded() {
        SearchProbes probes = probes("đa luồng", alias("multithreading"));

        assertThat(probes.ftsProbes()).contains(new SearchProbes.FtsProbe(
                "multithreading", Set.of(0, 1), SearchProbes.FtsProbe.Type.ALIAS));
        assertThat(probes.exactLookups())
                .filteredOn(SearchProbes.ExactLookup::fromAlias)
                .extracting(lookup -> lookup.expression().surface())
                .containsExactly("multithreading");
    }

    @Test
    void from_ShouldUseExactOnly_WhenAliasTargetIsSymbolName() {
        SearchProbes probes = probes("đa luồng", alias("C#"));

        assertThat(probes.ftsProbes())
                .noneMatch(probe -> probe.type() == SearchProbes.FtsProbe.Type.ALIAS);
        assertThat(probes.exactLookups())
                .anyMatch(SearchProbes.ExactLookup::fromAlias);
    }

    private SearchProbes probes(String query, AliasExpansion... expansions) {
        return SearchProbes.from(analyzer.analyze(query), List.of(expansions));
    }

    private static AliasExpansion alias(String target) {
        return new AliasExpansion("đa luồng", Set.of(0, 1), target, UUID.randomUUID());
    }
}
