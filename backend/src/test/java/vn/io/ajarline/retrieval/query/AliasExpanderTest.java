package vn.io.ajarline.retrieval.query;

import org.junit.jupiter.api.Test;
import vn.io.ajarline.retrieval.model.RetrievalConfig;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AliasExpanderTest {

    private final QueryAnalyzer analyzer = new QueryAnalyzer(
            new TechnicalExpressionExtractor(),
            RetrievalConfig.current().lowInformationWords());
    private final AliasExpander expander = new AliasExpander();

    @Test
    void expand_ShouldReturnEveryOtherExpression_WhenPhraseHasOneConcept() {
        AliasVocabulary.Concept concept = concept(
                auto("đa luồng"), manual("multithreading"), auto("concurrency"));

        List<AliasExpansion> result = expand("lỗi Đa Luồng khi chạy", concept);

        assertThat(result).containsExactly(
                new AliasExpansion("Đa Luồng", Set.of(1, 2), "multithreading", concept.id()),
                new AliasExpansion("Đa Luồng", Set.of(1, 2), "concurrency", concept.id()));
    }

    @Test
    void expand_ShouldReturnNothing_WhenAccentsAreMissing() {
        AliasVocabulary.Concept concept = concept(auto("đa luồng"), auto("multithreading"));

        assertThat(expand("da luong", concept)).isEmpty();
    }

    @Test
    void expand_ShouldReturnNothing_WhenMatchedExpressionIsManual() {
        AliasVocabulary.Concept concept = concept(manual("đa luồng"), auto("multithreading"));

        assertThat(expand("đa luồng", concept)).isEmpty();
    }

    @Test
    void expand_ShouldReturnNothing_WhenTwoConceptsHaveThePhrase() {
        AliasVocabulary.Concept first = concept(auto("luồng"), auto("thread"));
        AliasVocabulary.Concept second = concept(auto("luồng"), auto("stream"));

        assertThat(expand("luồng", first, second)).isEmpty();
    }

    @Test
    void expand_ShouldReturnNothing_WhenPunctuationSplitsThePhrase() {
        AliasVocabulary.Concept concept = concept(auto("đa luồng"), auto("multithreading"));

        assertThat(expand("đa, luồng", concept)).isEmpty();
    }

    @Test
    void expand_ShouldUseLongestPhrase_WhenShorterPhraseIsInside() {
        AliasVocabulary.Concept shorter = concept(auto("luồng"), auto("thread"));
        AliasVocabulary.Concept longer = concept(auto("đa luồng"), auto("multithreading"));

        assertThat(expand("đa luồng", shorter, longer))
                .extracting(AliasExpansion::targetText)
                .containsExactly("multithreading");
    }

    @Test
    void expand_ShouldNotUseShorterPhrase_WhenLongestPhraseIsNotClear() {
        AliasVocabulary.Concept shorter = concept(auto("luồng"), auto("thread"));
        AliasVocabulary.Concept first = concept(auto("đa luồng"), auto("multithreading"));
        AliasVocabulary.Concept second = concept(auto("đa luồng"), auto("concurrency"));

        assertThat(expand("đa luồng", shorter, first, second)).isEmpty();
    }

    @Test
    void expand_ShouldStopAfterOneStep_WhenTargetBelongsToAnotherConcept() {
        AliasVocabulary.Concept first = concept(auto("đa luồng"), auto("multithreading"));
        AliasVocabulary.Concept second = concept(auto("multithreading"), auto("song song"));

        assertThat(expand("đa luồng", first, second))
                .extracting(AliasExpansion::targetText)
                .containsExactly("multithreading");
    }

    @Test
    void expand_ShouldMatchPhrase_WhenExpressionHasMarks() {
        AliasVocabulary.Concept concept = concept(auto("C#"), auto("C sharp"));

        assertThat(expand("học C#?", concept))
                .extracting(AliasExpansion::targetText)
                .containsExactly("C sharp");
    }

    private List<AliasExpansion> expand(String query, AliasVocabulary.Concept... concepts) {
        return expander.expand(
                analyzer.analyze(query), new AliasVocabulary(1, Arrays.asList(concepts)));
    }

    private static AliasVocabulary.Concept concept(AliasVocabulary.Expression... expressions) {
        return new AliasVocabulary.Concept(UUID.randomUUID(), Arrays.asList(expressions));
    }

    private static AliasVocabulary.Expression auto(String text) {
        return expression(text, true);
    }

    private static AliasVocabulary.Expression manual(String text) {
        return expression(text, false);
    }

    private static AliasVocabulary.Expression expression(String text, boolean autoExpand) {
        return new AliasVocabulary.Expression(
                text, ExpressionNormalizer.normalize(text), autoExpand);
    }
}
