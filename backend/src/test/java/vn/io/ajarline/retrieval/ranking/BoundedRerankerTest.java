package vn.io.ajarline.retrieval.ranking;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import vn.io.ajarline.retrieval.model.Adjustment;
import vn.io.ajarline.retrieval.model.FusionRank;
import vn.io.ajarline.retrieval.model.LexicalEvidence;
import vn.io.ajarline.retrieval.model.RankingRuleName;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static vn.io.ajarline.retrieval.model.LexicalEvidenceTestBuilder.evidence;

class BoundedRerankerTest {

    private static final UUID FIRST = new UUID(0, 1);
    private static final UUID SECOND = new UUID(0, 2);
    private static final UUID THIRD = new UUID(0, 3);

    private final BoundedReranker reranker =
            new BoundedReranker(RetrievalConfig.current());

    @Test
    void rerank_ShouldDivideByTheHighestScore_WhenNoRuleApplies() {
        List<RetrievalCandidate> ranked = rerank(
                List.of(merged(FIRST, 0.5), merged(SECOND, 0.25), merged(THIRD, 0.125)),
                List.of());

        assertThat(ranked)
                .extracting(
                        candidate -> candidate.rerank().base(),
                        candidate -> candidate.rerank().factor(),
                        candidate -> candidate.rerank().finalScore())
                .containsExactly(
                        tuple(1.0, 1.0, 1.0),
                        tuple(0.5, 1.0, 0.5),
                        tuple(0.25, 1.0, 0.25));
    }

    @ParameterizedTest
    @CsvSource({
            " 0.125, -0.0625, 1.0625",
            " 0.25,   0.125,  1.25",
            "-0.25,  -0.125,  0.75"
    })
    void rerank_ShouldAddOnceAndKeepTheFactorInItsLimits_WhenTwoRulesApply(
            double first, double second, double factor) {
        List<RetrievalCandidate> ranked = rerank(
                List.of(merged(FIRST, 0.5)),
                List.of(boost(Map.of(FIRST, first)), boost(Map.of(FIRST, second))));

        assertThat(ranked.getFirst().rerank().factor()).isEqualTo(factor);
        assertThat(ranked.getFirst().rerank().finalScore()).isEqualTo(factor);
        assertThat(ranked.getFirst().rerank().adjustments())
                .extracting(Adjustment::value)
                .containsExactly(first, second);
    }

    @Test
    void rerank_ShouldMoveACandidateUp_WhenItsFinalScoreIsHigher() {
        List<RetrievalCandidate> ranked = rerank(
                List.of(merged(FIRST, 1.0), merged(SECOND, 0.9)),
                List.of(boost(Map.of(SECOND, 0.25))));

        assertThat(ids(ranked)).containsExactly(SECOND, FIRST);
    }

    @Test
    void rerank_ShouldPutTheHigherBaseFirst_WhenFinalScoresAreEqual() {
        // The weaker candidate has the smaller id, so the id alone never decides.
        List<RetrievalCandidate> ranked = rerank(
                List.of(merged(SECOND, 1.0), merged(FIRST, 0.8)),
                List.of(boost(Map.of(FIRST, 0.25))));

        assertThat(ranked)
                .extracting(candidate -> candidate.rerank().finalScore())
                .containsExactly(1.0, 1.0);
        assertThat(ids(ranked)).containsExactly(SECOND, FIRST);
    }

    @Test
    void rerank_ShouldOrderById_WhenBothScoresAreEqual() {
        List<RetrievalCandidate> oneWay = rerank(
                List.of(merged(SECOND, 0.5), merged(FIRST, 0.5)), List.of());
        List<RetrievalCandidate> otherWay = rerank(
                List.of(merged(FIRST, 0.5), merged(SECOND, 0.5)), List.of());

        assertThat(ids(oneWay)).containsExactly(FIRST, SECOND);
        assertThat(otherWay).isEqualTo(oneWay);
    }

    @Test
    void rerank_ShouldKeepEvidenceAndFusionRank_WhenTheOrderChanges() {
        RetrievalCandidate stays = merged(FIRST, 1.0);
        RetrievalCandidate moves = merged(SECOND, 0.9);

        List<RetrievalCandidate> ranked = rerank(
                List.of(stays, moves), List.of(boost(Map.of(SECOND, 0.25))));

        assertThat(ranked)
                .extracting(
                        RetrievalCandidate::contentId,
                        RetrievalCandidate::lexical,
                        RetrievalCandidate::semantic,
                        RetrievalCandidate::fusion)
                .containsExactly(
                        tuple(SECOND, moves.lexical(), null, moves.fusion()),
                        tuple(FIRST, stays.lexical(), null, stays.fusion()));
    }

    @Test
    void rerank_ShouldKeepTheFusionOrder_WhenEveryAdjustmentIsZero() {
        List<RetrievalCandidate> pool = List.of(
                merged(THIRD, 0.5), merged(FIRST, 0.25), merged(SECOND, 0.25));

        List<RetrievalCandidate> ranked =
                rerank(pool, List.of(boost(Map.of())));

        assertThat(ids(ranked)).containsExactly(THIRD, FIRST, SECOND);
    }

    @Test
    void rerank_ShouldReturnNothing_WhenThePoolIsEmpty() {
        assertThat(rerank(List.of(), List.of())).isEmpty();
    }

    @Test
    void rerank_ShouldReject_WhenACandidateIsNotMerged() {
        RetrievalCandidate oneBranch = evidence().matched(1, 2).candidate(FIRST);

        assertThatThrownBy(() -> rerank(List.of(oneBranch), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rerank_ShouldReject_WhenACandidateAlreadyHasAScore() {
        List<RetrievalCandidate> ranked =
                rerank(List.of(merged(FIRST, 0.5)), List.of());

        assertThatThrownBy(() -> rerank(ranked, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private List<RetrievalCandidate> rerank(
            List<RetrievalCandidate> pool, List<RankingRule> rules) {
        return reranker.rerank(pool, rules, RankingContext.forS4(List.of()));
    }

    private static RetrievalCandidate merged(UUID contentId, double score) {
        LexicalEvidence lexical =
                evidence().matched(1, 2).candidate(contentId).lexical();
        return new RetrievalCandidate(
                contentId, lexical, null, new FusionRank(1, null, score));
    }

    private static RankingRule boost(Map<UUID, Double> values) {
        return (candidate, context) -> Optional.ofNullable(values.get(candidate.contentId()))
                .map(value -> new Adjustment(
                        RankingRuleName.EXACT_EVIDENCE, value, "test"));
    }

    private static List<UUID> ids(List<RetrievalCandidate> candidates) {
        return candidates.stream().map(RetrievalCandidate::contentId).toList();
    }
}
