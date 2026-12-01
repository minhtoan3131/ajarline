package vn.io.ajarline.retrieval.ranking;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import vn.io.ajarline.retrieval.model.Adjustment;
import vn.io.ajarline.retrieval.model.ExactHit;
import vn.io.ajarline.retrieval.model.RankingRuleName;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.model.SemanticEvidence;
import vn.io.ajarline.retrieval.query.ExpressionSourceKind;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.io.ajarline.retrieval.model.LexicalEvidenceTestBuilder.evidence;
import static vn.io.ajarline.retrieval.model.LexicalHitFixture.CONTENT_ID;
import static vn.io.ajarline.retrieval.model.LexicalHitFixture.aliasExact;
import static vn.io.ajarline.retrieval.model.LexicalHitFixture.typedExact;
import static vn.io.ajarline.retrieval.query.ExpressionSourceKind.BODY;
import static vn.io.ajarline.retrieval.query.ExpressionSourceKind.CODE_BLOCK;
import static vn.io.ajarline.retrieval.query.ExpressionSourceKind.HEADING;
import static vn.io.ajarline.retrieval.query.ExpressionSourceKind.TITLE;

class ExactEvidenceRuleTest {

    private final ExactEvidenceRule rule = new ExactEvidenceRule(RetrievalConfig.current());
    private static final RankingContext NO_SIGNALS = RankingContext.forS4(List.of());

    @ParameterizedTest
    @CsvSource({
            "tryLock, TITLE,       0.10",
            "tryLock, HEADING,     0.07",
            "tryLock, TOPIC,       0.07",
            "tryLock, INLINE_CODE, 0.07",
            "tryLock, BODY,        0.04",
            "trylock, TITLE,       0.04",
            "trylock, HEADING,     0.04",
            "trylock, TOPIC,       0.04",
            "trylock, INLINE_CODE, 0.04"
    })
    void adjust_ShouldUseTheTypedWeight_WhenTheTypedTextMatches(
            String typed, ExpressionSourceKind source, double weight) {
        Optional<Adjustment> adjustment =
                adjust(typedExact(typed, "tryLock", source, 0));

        assertThat(adjustment).map(Adjustment::value).contains(weight);
        assertThat(adjustment).map(Adjustment::rule)
                .contains(RankingRuleName.EXACT_EVIDENCE);
    }

    @ParameterizedTest
    @CsvSource({
            "tryLock, TITLE",
            "trylock, TITLE",
            "tryLock, HEADING",
            "tryLock, TOPIC",
            "trylock, INLINE_CODE"
    })
    void adjust_ShouldUseTheAliasWeight_WhenAnAliasMatchesAStrongSource(
            String alias, ExpressionSourceKind source) {
        Optional<Adjustment> adjustment =
                adjust(aliasExact(alias, "tryLock", source, 0));

        assertThat(adjustment).map(Adjustment::value).contains(0.02);
    }

    @ParameterizedTest
    @CsvSource({
            "trylock, BODY,       false",
            "tryLock, BODY,       true",
            "trylock, BODY,       true",
            "tryLock, CODE_BLOCK, false",
            "trylock, CODE_BLOCK, false",
            "tryLock, CODE_BLOCK, true"
    })
    void adjust_ShouldAddNothing_WhenTheMatchIsTooWeak(
            String lookup, ExpressionSourceKind source, boolean fromAlias) {
        ExactHit hit = fromAlias
                ? aliasExact(lookup, "tryLock", source, 0)
                : typedExact(lookup, "tryLock", source, 0);

        assertThat(adjust(hit)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"Java, Java", "java, Java", "HTTP, HTTP"})
    void adjust_ShouldAddNothing_WhenTheExpressionIsGeneric(String typed, String stored) {
        assertThat(adjust(typedExact(typed, stored, TITLE, 0))).isEmpty();
    }

    @Test
    void adjust_ShouldCountOnlyTheBestHit_WhenThereAreManyHits() {
        Optional<Adjustment> adjustment = adjust(
                typedExact("tryLock", "tryLock", BODY, 0),
                aliasExact("tryLock", "tryLock", TITLE, 0),
                typedExact("tryLock", "tryLock", HEADING, 0),
                typedExact("tryLock", "tryLock", CODE_BLOCK, 0));

        assertThat(adjustment).map(Adjustment::value).contains(0.07);
    }

    @Test
    void adjust_ShouldDescribeTheHit_WhenItAddsAWeight() {
        assertThat(adjust(typedExact("tryLock", "tryLock", TITLE, 0)))
                .map(Adjustment::evidence)
                .contains("TITLE same-case \"tryLock\"");
        assertThat(adjust(aliasExact("trylock", "tryLock", HEADING, 0)))
                .map(Adjustment::evidence)
                .contains("HEADING other-case alias \"tryLock\"");
    }

    @Test
    void adjust_ShouldAddNothing_WhenThereIsNoExactHit() {
        RetrievalCandidate wordsOnly = evidence().matched(1, 2).candidate(CONTENT_ID);
        RetrievalCandidate meaningOnly = RetrievalCandidate.semantic(
                CONTENT_ID, new SemanticEvidence(0, 1, 0.9));

        assertThat(rule.adjust(wordsOnly, NO_SIGNALS)).isEmpty();
        assertThat(rule.adjust(meaningOnly, NO_SIGNALS)).isEmpty();
    }

    private Optional<Adjustment> adjust(ExactHit... hits) {
        return rule.adjust(evidence().exact(hits).candidate(CONTENT_ID), NO_SIGNALS);
    }
}
