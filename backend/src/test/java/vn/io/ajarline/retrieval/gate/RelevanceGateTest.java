package vn.io.ajarline.retrieval.gate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import vn.io.ajarline.retrieval.model.ExactHit;
import vn.io.ajarline.retrieval.model.FusionRank;
import vn.io.ajarline.retrieval.model.GateDecision;
import vn.io.ajarline.retrieval.model.LexicalEvidence;
import vn.io.ajarline.retrieval.model.LexicalField;
import vn.io.ajarline.retrieval.model.RankingConfig;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.model.SemanticEvidence;
import vn.io.ajarline.retrieval.query.ExpressionSourceKind;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.io.ajarline.retrieval.model.LexicalEvidenceTestBuilder.evidence;
import static vn.io.ajarline.retrieval.model.LexicalHitFixture.CONTENT_ID;
import static vn.io.ajarline.retrieval.model.LexicalHitFixture.aliasExact;
import static vn.io.ajarline.retrieval.model.LexicalHitFixture.typedExact;

class RelevanceGateTest {

    private final RelevanceGate gate = new RelevanceGate(RetrievalConfig.current());
    private final double semanticThreshold =
            RetrievalConfig.current().semanticSimilarityThreshold();

    @ParameterizedTest
    @CsvSource({
            "TITLE",
            "HEADING",
            "TOPIC",
            "INLINE_CODE"
    })
    void evaluate_ShouldPassStrongExact_WhenAllFourRulesHold(ExpressionSourceKind source) {
        RetrievalCandidate candidate = evidence()
                .exact(typedExact("Transactional", "Transactional", source))
                .candidate(CONTENT_ID);

        GateDecision decision = decide(candidate);

        assertThat(decision.routes()).containsExactly(GateDecision.Route.STRONG_EXACT);
        assertThat(decision.reason()).isEqualTo(GateDecision.Reason.PASSED);
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @MethodSource("weakExactHits")
    void evaluate_ShouldFail_WhenOneStrongExactRuleIsBroken(String rule, ExactHit hit) {
        GateDecision decision = decide(evidence().exact(hit).candidate(CONTENT_ID));

        assertThat(decision.passed()).isFalse();
        assertThat(decision.reason()).isEqualTo(GateDecision.Reason.LOW_LEXICAL_QUALITY);
    }

    static Stream<Arguments> weakExactHits() {
        return Stream.of(
                Arguments.of("alias",
                        aliasExact("Lock", "Lock", ExpressionSourceKind.TITLE)),
                Arguments.of("other letter case",
                        typedExact("lock", "Lock", ExpressionSourceKind.TITLE)),
                Arguments.of("body",
                        typedExact("Lock", "Lock", ExpressionSourceKind.BODY)),
                Arguments.of("code block",
                        typedExact("Lock", "Lock", ExpressionSourceKind.CODE_BLOCK)),
                Arguments.of("generic",
                        typedExact("HTTP", "HTTP", ExpressionSourceKind.TITLE)));
    }

    @ParameterizedTest
    @CsvSource({
            "1, 2, true",
            "2, 3, true",
            "2, 2, true",
            "1, 3, false",
            "0, 2, false"
    })
    void evaluate_ShouldUseThreshold_WhenCheckingLexicalQuality(
            int matched, int total, boolean passes) {
        GateDecision decision =
                decide(evidence().matched(matched, total).candidate(CONTENT_ID));

        assertThat(decision.passed()).isEqualTo(passes);
        assertThat(decision.routes().contains(GateDecision.Route.LEXICAL)).isEqualTo(passes);
    }

    @Test
    void evaluate_ShouldFailLexical_WhenQueryHasNoUnit() {
        GateDecision decision = decide(evidence().matched(0, 0).candidate(CONTENT_ID));

        assertThat(decision.passed()).isFalse();
        assertThat(decision.reason()).isEqualTo(GateDecision.Reason.NO_MEANINGFUL_UNIT);
    }

    @Test
    void evaluate_ShouldKeepEveryRoute_WhenBothRoutesHold() {
        RetrievalCandidate candidate = evidence()
                .matched(1, 1)
                .exact(typedExact("Lock", "Lock", ExpressionSourceKind.TITLE))
                .candidate(CONTENT_ID);

        assertThat(decide(candidate).routes()).containsExactlyInAnyOrder(
                GateDecision.Route.STRONG_EXACT, GateDecision.Route.LEXICAL);
    }

    @Test
    void evaluate_ShouldFail_WhenOnlyRankingEvidenceIsStrong() {
        RetrievalCandidate candidate = evidence()
                .matched(0, 3)
                .phraseMatched()
                .bestField(LexicalField.A)
                .ftsRank(100)
                .candidate(CONTENT_ID);

        assertThat(decide(candidate).passed()).isFalse();
    }

    @Test
    void evaluate_ShouldKeepOrderAndEveryCandidate_WhenSomeFail() {
        RetrievalCandidate weak = evidence().candidate(new UUID(0, 1));
        RetrievalCandidate strong = evidence().matched(2, 2).candidate(new UUID(0, 2));

        List<GateDecision> decisions = gate.evaluate(List.of(weak, strong));

        assertThat(decisions).extracting(GateDecision::candidate)
                .containsExactly(weak, strong);
        assertThat(decisions).extracting(GateDecision::passed)
                .containsExactly(false, true);
    }

    @Test
    void evaluate_ShouldPassSemantic_WhenSimilarityReachesThreshold() {
        GateDecision decision = decide(near(CONTENT_ID, semanticThreshold));

        assertThat(decision.routes()).containsExactly(GateDecision.Route.SEMANTIC);
        assertThat(decision.reason()).isEqualTo(GateDecision.Reason.PASSED);
    }

    @Test
    void evaluate_ShouldFailSemantic_WhenSimilarityIsJustBelowThreshold() {
        GateDecision decision =
                decide(near(CONTENT_ID, Math.nextDown(semanticThreshold)));

        assertThat(decision.passed()).isFalse();
        assertThat(decision.reason())
                .isEqualTo(GateDecision.Reason.LOW_SEMANTIC_SIMILARITY);
    }

    @Test
    void evaluate_ShouldFailEveryCandidate_WhenEvenTheFirstIsBelowThreshold() {
        List<GateDecision> decisions = gate.evaluate(List.of(
                near(new UUID(0, 1), Math.nextDown(semanticThreshold)),
                near(new UUID(0, 2), 0)));

        assertThat(decisions).extracting(GateDecision::passed)
                .containsExactly(false, false);
    }

    @Test
    void evaluate_ShouldPassCombined_WhenStrengthIsExactlyAtThreshold() {
        GateDecision decision = decideCombined(0.5, both(1, 2, 0.75));

        assertThat(decision.routes()).containsExactly(GateDecision.Route.COMBINED);
        assertThat(decision.reason()).isEqualTo(GateDecision.Reason.PASSED);
        assertThat(decision.combinedStrength()).isEqualTo(0.5);
    }

    @Test
    void evaluate_ShouldFailCombined_WhenStrengthIsJustBelowThreshold() {
        GateDecision decision =
                decideCombined(0.5, both(1, 2, Math.nextDown(0.75)));

        assertThat(decision.passed()).isFalse();
        assertThat(decision.reason())
                .isEqualTo(GateDecision.Reason.LOW_COMBINED_EVIDENCE);
        assertThat(decision.combinedStrength()).isLessThan(0.5);
    }

    @ParameterizedTest(name = "[{index}] {0}/{1}, similarity={2}")
    @CsvSource({
            "1, 4, 0.75",
            "1, 2, 0.625"
    })
    void evaluate_ShouldPassCombined_WhenOneValueIsExactlyAtItsFloor(
            int matched, int total, double similarity) {
        GateDecision decision =
                decideCombined(0.25, both(matched, total, similarity));

        assertThat(decision.routes()).containsExactly(GateDecision.Route.COMBINED);
    }

    @Test
    void evaluate_ShouldFailCombined_WhenQualityIsBelowItsFloor() {
        GateDecision decision = decideCombined(0.25, both(249, 1000, 0.86));

        assertThat(decision.combinedStrength()).isGreaterThan(0.25);
        assertThat(decision.passed()).isFalse();
    }

    @Test
    void evaluate_ShouldFailCombined_WhenSimilarityIsBelowItsFloor() {
        GateDecision decision =
                decideCombined(0.25, both(1, 2, Math.nextDown(0.625)));

        assertThat(decision.combinedStrength()).isEqualTo(0.25);
        assertThat(decision.passed()).isFalse();
    }

    @Test
    void evaluate_ShouldKeepEveryRoute_WhenCombinedAndSemanticBothHold() {
        GateDecision decision = decideCombined(0.5, both(1, 2, 0.875));

        assertThat(decision.routes()).containsExactlyInAnyOrder(
                GateDecision.Route.SEMANTIC, GateDecision.Route.COMBINED);
    }

    @ParameterizedTest
    @CsvSource({
            "2, 2, 0.9, 1.0",
            "0, 2, -0.5, 0.0"
    })
    void evaluate_ShouldKeepStrengthFromZeroToOne_WhenEvidenceIsExtreme(
            int matched, int total, double similarity, double strength) {
        GateDecision decision =
                decideCombined(0.5, both(matched, total, similarity));

        assertThat(decision.combinedStrength()).isEqualTo(strength);
    }

    @Test
    void evaluate_ShouldFail_WhenBothRanksAreFirstButEvidenceIsWeak() {
        RetrievalCandidate weak = both(1, 5, 0.1);
        RetrievalCandidate first = new RetrievalCandidate(
                CONTENT_ID, weak.lexical(), weak.semantic(),
                new FusionRank(1, 1, 2.0 / 61));

        GateDecision decision = decideCombined(0.5, first);

        assertThat(decision.passed()).isFalse();
        assertThat(decision.reason())
                .isEqualTo(GateDecision.Reason.LOW_COMBINED_EVIDENCE);
    }

    @Test
    void evaluate_ShouldHaveNoStrength_WhenOneKindOfEvidenceIsMissing() {
        RetrievalCandidate wordsOnly = evidence().matched(2, 2).candidate(CONTENT_ID);

        assertThat(decide(wordsOnly).combinedStrength()).isNull();
        assertThat(decide(near(CONTENT_ID, 1)).combinedStrength()).isNull();
    }

    // The spread rule uses values that a double keeps exactly: 0.125 is a power of two.
    private static final double MIN_SPREAD = 0.125;

    private static RelevanceGate spreadGate(double minSpread) {
        return new RelevanceGate(new RetrievalConfig(
                "test", 50, 0.75, 50, 0.875,
                60, 1, 1, 0.25, 0.625, 0.5, minSpread,
                Set.of(), Set.of(), RankingConfig.current()));
    }

    // Ten candidates: the first has the top value, the other nine have the same lower value.
    private static List<RetrievalCandidate> pool(int size, double top, double rest) {
        return java.util.stream.IntStream.range(0, size)
                .mapToObj(i -> near(new UUID(0, i), i == 0 ? top : rest))
                .toList();
    }

    @Test
    void evaluate_ShouldFailEverySemanticRoute_WhenTheSpreadIsBelowTheMinimum() {
        // Spread 0.109375, below 0.125, although the best value is far above the threshold.
        List<GateDecision> decisions =
                spreadGate(MIN_SPREAD).evaluate(pool(10, 0.9375, 0.828125));

        assertThat(decisions).noneMatch(GateDecision::passed);
        assertThat(decisions).extracting(GateDecision::reason)
                .containsOnly(GateDecision.Reason.LOW_SEMANTIC_SPREAD);
    }

    @Test
    void evaluate_ShouldPassSemantic_WhenTheSpreadIsExactlyTheMinimum() {
        List<GateDecision> decisions =
                spreadGate(MIN_SPREAD).evaluate(pool(10, 0.9375, 0.8125));

        assertThat(decisions.getFirst().routes()).containsExactly(GateDecision.Route.SEMANTIC);
    }

    @Test
    void evaluate_ShouldNotApplySpread_WhenFewerThanTenCandidatesHaveSemanticEvidence() {
        List<GateDecision> decisions =
                spreadGate(MIN_SPREAD).evaluate(pool(9, 0.9375, 0.9375));

        assertThat(decisions.getFirst().passed()).isTrue();
    }

    @Test
    void evaluate_ShouldNotApplySpread_WhenTheMinimumIsZero() {
        List<GateDecision> decisions =
                spreadGate(0.0).evaluate(pool(10, 0.9375, 0.9375));

        assertThat(decisions).allMatch(GateDecision::passed);
    }

    @Test
    void evaluate_ShouldKeepLexicalAndStrongExact_WhenTheSpreadIsFlat() {
        RetrievalCandidate exact = evidence()
                .exact(typedExact("Transactional", "Transactional", ExpressionSourceKind.TITLE))
                .candidate(new UUID(1, 1));
        java.util.ArrayList<RetrievalCandidate> candidates =
                new java.util.ArrayList<>(pool(10, 0.9375, 0.9375));
        candidates.add(exact);

        List<GateDecision> decisions = spreadGate(MIN_SPREAD).evaluate(candidates);

        assertThat(decisions.getLast().routes()).containsExactly(GateDecision.Route.STRONG_EXACT);
        assertThat(decisions.subList(0, 10)).noneMatch(GateDecision::passed);
    }

    @Test
    void evaluate_ShouldFailCombined_WhenTheSpreadIsFlat() {
        RetrievalCandidate combined = both(2, 2, 0.9375);
        java.util.ArrayList<RetrievalCandidate> candidates =
                new java.util.ArrayList<>(pool(9, 0.9375, 0.9375));
        candidates.add(combined);

        GateDecision decision = spreadGate(MIN_SPREAD).evaluate(candidates).getLast();

        assertThat(decision.routes()).doesNotContain(
                GateDecision.Route.COMBINED, GateDecision.Route.SEMANTIC);
    }

    private static RetrievalCandidate both(int matched, int total, double similarity) {
        LexicalEvidence lexical =
                evidence().matched(matched, total).candidate(CONTENT_ID).lexical();
        return new RetrievalCandidate(
                CONTENT_ID, lexical, new SemanticEvidence(0, 1, similarity), null);
    }

    private static GateDecision decideCombined(
            double combinedThreshold, RetrievalCandidate candidate) {
        RetrievalConfig config = new RetrievalConfig(
                "test", 50, 0.75, 50, 0.875,
                60, 1, 1, 0.25, 0.625, combinedThreshold, 0.0,
                Set.of(), Set.of(), RankingConfig.current());
        return new RelevanceGate(config).evaluate(List.of(candidate)).getFirst();
    }

    private static RetrievalCandidate near(UUID contentId, double similarity) {
        return RetrievalCandidate.semantic(
                contentId, new SemanticEvidence(0, 1, similarity));
    }

    private GateDecision decide(RetrievalCandidate candidate) {
        return gate.evaluate(List.of(candidate)).getFirst();
    }
}
