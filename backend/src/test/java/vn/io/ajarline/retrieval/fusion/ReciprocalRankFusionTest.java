package vn.io.ajarline.retrieval.fusion;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import vn.io.ajarline.retrieval.model.FusionRank;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static vn.io.ajarline.retrieval.model.LexicalEvidenceTestBuilder.evidence;
import static vn.io.ajarline.retrieval.model.LexicalHitFixture.aliasExact;

class ReciprocalRankFusionTest {

    private static final UUID FIRST = new UUID(0, 1);
    private static final UUID SECOND = new UUID(0, 2);
    private static final UUID THIRD = new UUID(0, 3);

    private final ReciprocalRankFusion fusion = fusionWithWeights(1, 1);

    @Test
    void fuse_ShouldScoreByRank_WhenItemsAreInOneOrBothLists() {
        List<RetrievalCandidate> merged = fusion.fuse(
                List.of(byWords(FIRST), byWords(SECOND)),
                List.of(byMeaning(SECOND, 0.9), byMeaning(THIRD, 0.8)));

        assertThat(merged)
                .extracting(RetrievalCandidate::contentId, RetrievalCandidate::fusion)
                .containsExactly(
                        tuple(SECOND, new FusionRank(2, 1, 1.0 / 62 + 1.0 / 61)),
                        tuple(FIRST, new FusionRank(1, null, 1.0 / 61)),
                        tuple(THIRD, new FusionRank(null, 2, 1.0 / 62)));
    }

    @Test
    void fuse_ShouldUseEachWeightForItsList_WhenWeightsDiffer() {
        List<RetrievalCandidate> merged = fusionWithWeights(2, 3).fuse(
                List.of(byWords(FIRST)), List.of(byMeaning(SECOND, 0.9)));

        assertThat(merged)
                .extracting(RetrievalCandidate::contentId,
                        candidate -> candidate.fusion().score())
                .containsExactly(tuple(SECOND, 3.0 / 61), tuple(FIRST, 2.0 / 61));
    }

    @Test
    void fuse_ShouldIgnoreBranchScores_WhenRanksAreEqual() {
        RetrievalCandidate strong = evidence()
                .matched(2, 2)
                .ftsRank(100)
                .candidate(FIRST);

        List<RetrievalCandidate> merged =
                fusion.fuse(List.of(strong), List.of(byMeaning(SECOND, 0.01)));

        assertThat(merged)
                .extracting(candidate -> candidate.fusion().score())
                .containsExactly(1.0 / 61, 1.0 / 61);
    }

    @Test
    void fuse_ShouldOrderByContentId_WhenScoresAreEqual() {
        List<RetrievalCandidate> oneWay = fusion.fuse(
                List.of(byWords(SECOND)), List.of(byMeaning(FIRST, 0.9)));
        List<RetrievalCandidate> otherWay = fusion.fuse(
                List.of(byWords(FIRST)), List.of(byMeaning(SECOND, 0.9)));

        assertThat(oneWay).extracting(RetrievalCandidate::contentId)
                .containsExactly(FIRST, SECOND);
        assertThat(otherWay).extracting(RetrievalCandidate::contentId)
                .containsExactly(FIRST, SECOND);
    }

    @Test
    void fuse_ShouldKeepAllEvidence_WhenBothListsHaveTheItem() {
        RetrievalCandidate words = evidence()
                .matched(1, 2)
                .exact(aliasExact("Lock", "Lock", ExpressionSourceKind.TITLE))
                .candidate(FIRST);
        RetrievalCandidate meaning = byMeaning(FIRST, 0.9);

        List<RetrievalCandidate> merged =
                fusion.fuse(List.of(words), List.of(meaning));

        assertThat(merged).singleElement().satisfies(candidate -> {
            assertThat(candidate.lexical()).isEqualTo(words.lexical());
            assertThat(candidate.semantic()).isEqualTo(meaning.semantic());
        });
    }

    @Test
    void fuse_ShouldReturnNothing_WhenBothListsAreEmpty() {
        assertThat(fusion.fuse(List.of(), List.of())).isEmpty();
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @MethodSource("wrongInputs")
    void fuse_ShouldReject_WhenInputIsWrong(
            String rule,
            List<RetrievalCandidate> lexical,
            List<RetrievalCandidate> semantic) {
        assertThatThrownBy(() -> fusion.fuse(lexical, semantic))
                .isInstanceOf(IllegalArgumentException.class);
    }

    static Stream<Arguments> wrongInputs() {
        RetrievalCandidate words = byWords(FIRST);
        RetrievalCandidate meaning = byMeaning(FIRST, 0.9);
        RetrievalCandidate both = new RetrievalCandidate(
                FIRST, words.lexical(), meaning.semantic(), null);
        RetrievalCandidate merged = new RetrievalCandidate(
                FIRST, words.lexical(), null, new FusionRank(1, null, 0.1));
        return Stream.of(
                Arguments.of("twice in the lexical list",
                        List.of(words, words), List.of()),
                Arguments.of("twice in the semantic list",
                        List.of(), List.of(meaning, meaning)),
                Arguments.of("semantic candidate in the lexical list",
                        List.of(meaning), List.of()),
                Arguments.of("lexical candidate in the semantic list",
                        List.of(), List.of(words)),
                Arguments.of("both kinds of evidence",
                        List.of(both), List.of()),
                Arguments.of("already merged",
                        List.of(merged), List.of()));
    }

    private static ReciprocalRankFusion fusionWithWeights(
            double lexicalWeight, double semanticWeight) {
        return new ReciprocalRankFusion(new RetrievalConfig(
                "test", 50, 0.5, 50, 0.8,
                60, lexicalWeight, semanticWeight, 0.3, 0.7, 0.5, 0.0,
                Set.of(), Set.of(), RankingConfig.current()));
    }

    private static RetrievalCandidate byWords(UUID contentId) {
        return evidence().matched(1, 2).candidate(contentId);
    }

    private static RetrievalCandidate byMeaning(UUID contentId, double similarity) {
        return RetrievalCandidate.semantic(
                contentId, new SemanticEvidence(0, 1, similarity));
    }
}
