package vn.io.ajarline.evaluation.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.retrieval.contract.EvaluationResult;
import vn.io.ajarline.retrieval.contract.SearchPolicy;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class EvaluationMetricsTest {

    private static final double EPSILON = 0.0001;
    private static final UUID A = id(1);
    private static final UUID B = id(2);
    private static final UUID C = id(3);
    private static final UUID UNJUDGED = id(9);

    @Test
    void score_ShouldGiveOne_WhenResultsFollowTheIdealOrder() {
        CaseScore.Scored score = scored(run(exactCase(highly(A), acceptable(B)), List.of(A, B)));

        assertThat(score.ndcg()).isCloseTo(1.0, within(EPSILON));
        assertThat(score.recall()).isCloseTo(1.0, within(EPSILON));
        assertThat(score.reciprocalRank()).isCloseTo(1.0, within(EPSILON));
        assertThat(score.unjudged()).isZero();
    }

    @Test
    void score_ShouldMatchTheHandCalculation_WhenResultsMixJudgedAndUnjudged() {
        EvaluationCase evaluationCase = exactCase(highly(A), acceptable(B), highly(C));

        CaseScore.Scored score = scored(run(evaluationCase, List.of(A, UNJUDGED, B)));

        assertThat(score.ndcg()).isCloseTo(0.6490, within(EPSILON));
        assertThat(score.recall()).isCloseTo(0.5, within(EPSILON));
        assertThat(score.reciprocalRank()).isCloseTo(1.0, within(EPSILON));
        assertThat(score.unjudged()).isEqualTo(1);
    }

    @Test
    void score_ShouldGiveZero_WhenNothingIsReturned() {
        CaseScore.Scored score = scored(run(exactCase(highly(A)), List.of()));

        assertThat(score.ndcg()).isEqualTo(0.0);
        assertThat(score.recall()).isEqualTo(0.0);
        assertThat(score.reciprocalRank()).isEqualTo(0.0);
    }

    @Test
    void score_ShouldUseTheFirstPositiveResult_WhenReciprocalRankIsComputed() {
        CaseScore.Scored score = scored(run(exactCase(acceptable(B)), List.of(UNJUDGED, B)));

        assertThat(score.reciprocalRank()).isCloseTo(0.5, within(EPSILON));
    }

    @Test
    void score_ShouldNotApplyRelevanceMetrics_WhenNoJudgmentIsPositive() {
        CaseScore.Scored score = scored(run(exactCase(irrelevant(A)), List.of(A)));

        assertThat(score.ndcg()).isNull();
        assertThat(score.recall()).isNull();
        assertThat(score.reciprocalRank()).isNull();
        assertThat(score.unjudged()).isZero();
    }

    @Test
    void score_ShouldNotApplyRecall_WhenNoJudgmentIsHighlyRelevant() {
        CaseScore.Scored score = scored(run(exactCase(acceptable(B)), List.of(B)));

        assertThat(score.recall()).isNull();
        assertThat(score.ndcg()).isCloseTo(1.0, within(EPSILON));
    }

    @Test
    void score_ShouldIgnoreResultsAfterTheTenth_WhenMoreThanTenAreReturned() {
        List<UUID> ids = new ArrayList<>();
        for (int number = 100; number < 110; number++) {
            ids.add(id(number));
        }
        ids.add(A);

        CaseScore.Scored score = scored(run(exactCase(highly(A)), ids));

        assertThat(score.ndcg()).isEqualTo(0.0);
        assertThat(score.recall()).isEqualTo(0.0);
        assertThat(score.reciprocalRank()).isEqualTo(0.0);
        assertThat(score.unjudged()).isEqualTo(10);
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @MethodSource("orderingCases")
    void score_ShouldFindOrderingViolations_WhenBeforeIsNotAboveAfter(
            String name, List<UUID> ids, int violations) {
        EvaluationCase evaluationCase = new EvaluationCase(
                "case-1", "a query", Set.of(ContentType.ARTICLE), QueryFamily.EXACT,
                List.of(acceptable(A), acceptable(B)),
                List.of(new OrderingConstraint(A, B)), false, false);

        CaseScore.Scored score = scored(run(evaluationCase, ids));

        assertThat(score.orderingViolations()).hasSize(violations);
    }

    static Stream<Arguments> orderingCases() {
        return Stream.of(
                arguments("after comes first", List.of(B, A), 1),
                arguments("before comes first", List.of(A, B), 0),
                arguments("only after is shown", List.of(B), 1),
                arguments("only before is shown", List.of(A), 0),
                arguments("none is shown", List.of(), 0));
    }

    @Test
    void score_ShouldFlagNonEmptyResult_WhenTheCaseExpectsNoResult() {
        EvaluationCase noResult = noResultCase();

        assertThat(scored(run(noResult, List.of())).nonEmptyOnNoResult()).isFalse();
        assertThat(scored(run(noResult, List.of(UNJUDGED))).nonEmptyOnNoResult()).isTrue();
        assertThat(scored(run(exactCase(highly(A)), List.of(A))).nonEmptyOnNoResult()).isNull();
    }

    @Test
    void score_ShouldExcludeTheRun_WhenTheSearchIsDegraded() {
        CaseRun degraded = run(exactCase(highly(A)), SearchPolicy.S5, List.of(A), SearchPolicy.S1, true);

        CaseScore score = EvaluationMetrics.score(degraded);

        assertThat(score).isInstanceOf(CaseScore.Excluded.class);
        assertThat(score.policy()).isEqualTo(SearchPolicy.S5);
    }

    @Test
    void score_ShouldExcludeTheRun_WhenTheRanPolicyIsNotTheRequestedPolicy() {
        CaseRun other = run(exactCase(highly(A)), SearchPolicy.S5, List.of(A), SearchPolicy.S4, false);

        assertThat(EvaluationMetrics.score(other)).isInstanceOf(CaseScore.Excluded.class);
    }

    @Test
    void summarize_ShouldAverageOnlyTheRunsWhereANumberApplies() {
        OrderingConstraint violation = new OrderingConstraint(A, B);
        List<CaseScore> scores = List.of(
                new CaseScore.Scored("c1", QueryFamily.EXACT, SearchPolicy.S1,
                        1.0, 1.0, 1.0, List.of(), 0, null),
                new CaseScore.Scored("c2", QueryFamily.EXACT, SearchPolicy.S1,
                        0.5, null, 0.5, List.of(violation), 2, null),
                new CaseScore.Scored("c3", QueryFamily.NO_RESULT, SearchPolicy.S1,
                        null, null, null, List.of(), 1, true),
                new CaseScore.Scored("c4", QueryFamily.NO_RESULT, SearchPolicy.S1,
                        null, null, null, List.of(), 0, false),
                new CaseScore.Excluded("c5", QueryFamily.EXACT, SearchPolicy.S1, "Degraded."));

        ScoreSummary summary = EvaluationMetrics.summarize(scores);

        assertThat(summary.cases()).isEqualTo(5);
        assertThat(summary.excluded()).isEqualTo(1);
        assertThat(summary.ndcg()).isEqualTo(0.75);
        assertThat(summary.recall()).isEqualTo(1.0);
        assertThat(summary.mrr()).isEqualTo(0.75);
        assertThat(summary.unjudged()).isEqualTo(3);
        assertThat(summary.orderingViolations()).isEqualTo(1);
        assertThat(summary.nonEmptyRate()).isEqualTo(0.5);
    }

    @Test
    void summarize_ShouldGiveNull_WhenNoRunIsScored() {
        List<CaseScore> scores = List.of(
                new CaseScore.Excluded("c1", QueryFamily.EXACT, SearchPolicy.S1, "Degraded."));

        ScoreSummary summary = EvaluationMetrics.summarize(scores);

        assertThat(summary.excluded()).isEqualTo(1);
        assertThat(summary.ndcg()).isNull();
        assertThat(summary.nonEmptyRate()).isNull();
    }

    @Test
    void round_ShouldKeepFourDigits() {
        assertThat(EvaluationMetrics.round(0.123456)).isEqualTo(0.1235);
        assertThat(EvaluationMetrics.round(2.0 / 3)).isEqualTo(0.6667);
    }

    private static CaseScore.Scored scored(CaseRun run) {
        return (CaseScore.Scored) EvaluationMetrics.score(run);
    }

    private static CaseRun run(EvaluationCase evaluationCase, List<UUID> ids) {
        return run(evaluationCase, SearchPolicy.S1, ids, SearchPolicy.S1, false);
    }

    private static CaseRun run(EvaluationCase evaluationCase, SearchPolicy requested,
                               List<UUID> ids, SearchPolicy ran, boolean degraded) {
        EvaluationResult result = new EvaluationResult(ids, ran, degraded, "m1-test", 1L, null);
        return new CaseRun(evaluationCase, requested, result, Duration.ofMillis(5));
    }

    private static EvaluationCase exactCase(Judgment... judgments) {
        return new EvaluationCase("case-1", "a query", Set.of(ContentType.ARTICLE),
                QueryFamily.EXACT, List.of(judgments), List.of(), false, false);
    }

    private static EvaluationCase noResultCase() {
        return new EvaluationCase("none-1", "a query", Set.of(ContentType.ARTICLE),
                QueryFamily.NO_RESULT, List.of(), List.of(), true, false);
    }

    private static Judgment highly(UUID id) {
        return new Judgment(id, Relevance.HIGHLY_RELEVANT);
    }

    private static Judgment acceptable(UUID id) {
        return new Judgment(id, Relevance.ACCEPTABLE);
    }

    private static Judgment irrelevant(UUID id) {
        return new Judgment(id, Relevance.IRRELEVANT);
    }

    private static UUID id(int number) {
        return new UUID(0, number);
    }
}
