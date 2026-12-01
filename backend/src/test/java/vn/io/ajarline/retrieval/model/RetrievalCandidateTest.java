package vn.io.ajarline.retrieval.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static vn.io.ajarline.retrieval.model.LexicalEvidenceTestBuilder.evidence;
import static vn.io.ajarline.retrieval.model.LexicalHitFixture.CONTENT_ID;

class RetrievalCandidateTest {

    private final LexicalEvidence lexical =
            evidence().matched(1, 2).candidate(CONTENT_ID).lexical();
    private final SemanticEvidence semantic = new SemanticEvidence(0, 1, 0.5);

    @Test
    void create_ShouldAccept_WhenEachRankHasItsEvidence() {
        FusionRank fusion = new FusionRank(1, 2, 0.1);

        RetrievalCandidate candidate =
                new RetrievalCandidate(CONTENT_ID, lexical, semantic, fusion);

        assertThat(candidate.fusion()).isEqualTo(fusion);
    }

    @Test
    void withRerank_ShouldKeepEvidenceAndRank_WhenCandidateIsMerged() {
        RetrievalCandidate merged = new RetrievalCandidate(
                CONTENT_ID, lexical, semantic, new FusionRank(1, 2, 0.1));
        RerankScore score = new RerankScore(1, List.of(), 1, 1);

        RetrievalCandidate ranked = merged.withRerank(score);

        assertThat(merged.rerank()).isNull();
        assertThat(ranked.rerank()).isEqualTo(score);
        assertThat(ranked.lexical()).isEqualTo(lexical);
        assertThat(ranked.semantic()).isEqualTo(semantic);
        assertThat(ranked.fusion()).isEqualTo(merged.fusion());
    }

    @Test
    void withRerank_ShouldReject_WhenCandidateIsNotMerged() {
        RetrievalCandidate oneBranch = RetrievalCandidate.lexical(CONTENT_ID, lexical);

        assertThatThrownBy(() -> oneBranch.withRerank(new RerankScore(1, List.of(), 1, 1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void create_ShouldReject_WhenARankHasNoEvidence() {
        assertThatThrownBy(() -> new RetrievalCandidate(
                CONTENT_ID, lexical, null, new FusionRank(1, 1, 0.1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RetrievalCandidate(
                CONTENT_ID, null, semantic, new FusionRank(1, 1, 0.1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void create_ShouldReject_WhenEvidenceHasNoRank() {
        assertThatThrownBy(() -> new RetrievalCandidate(
                CONTENT_ID, lexical, semantic, new FusionRank(1, null, 0.1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RetrievalCandidate(
                CONTENT_ID, lexical, semantic, new FusionRank(null, 1, 0.1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @CsvSource(value = {"null, null", "0, null", "null, 0", "-1, 1"}, nullValues = "null")
    void createRank_ShouldReject_WhenRanksAreWrong(
            Integer lexicalRank, Integer semanticRank) {
        assertThatThrownBy(() -> new FusionRank(lexicalRank, semanticRank, 0.1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -0.1, Double.NaN, Double.POSITIVE_INFINITY})
    void createRank_ShouldReject_WhenScoreIsNotPositive(double score) {
        assertThatThrownBy(() -> new FusionRank(1, null, score))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
