package vn.io.ajarline.retrieval.lexical;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import vn.io.ajarline.retrieval.model.LexicalEvidenceTestBuilder;
import vn.io.ajarline.retrieval.model.LexicalField;
import vn.io.ajarline.retrieval.model.RankingConfig;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.io.ajarline.retrieval.model.LexicalEvidenceTestBuilder.evidence;
import static vn.io.ajarline.retrieval.model.LexicalHitFixture.aliasExact;
import static vn.io.ajarline.retrieval.model.LexicalHitFixture.typedExact;
import static vn.io.ajarline.retrieval.query.ExpressionSourceKind.BODY;
import static vn.io.ajarline.retrieval.query.ExpressionSourceKind.HEADING;
import static vn.io.ajarline.retrieval.query.ExpressionSourceKind.TITLE;

class LexicalRankingPolicyTest {

    // The stronger candidate has the larger id, so the id alone never puts it first.
    private static final UUID STRONGER = new UUID(0, 2);
    private static final UUID WEAKER = new UUID(0, 1);

    private final LexicalRankingPolicy policy =
            new LexicalRankingPolicy(RetrievalConfig.current());

    @ParameterizedTest(name = "[{index}] {0}")
    @MethodSource("strongerAndWeaker")
    void rankAndCut_ShouldPutStrongerFirst_WhenOneKeyDiffers(
            String key, LexicalEvidenceTestBuilder stronger, LexicalEvidenceTestBuilder weaker) {
        List<RetrievalCandidate> result = policy.rankAndCut(
                List.of(weaker.candidate(WEAKER), stronger.candidate(STRONGER)));

        assertThat(result).extracting(RetrievalCandidate::contentId)
                .containsExactly(STRONGER, WEAKER);
    }

    static Stream<Arguments> strongerAndWeaker() {
        return Stream.of(
                Arguments.of("quality before exact",
                        evidence().matched(2, 2),
                        evidence().matched(1, 2)
                                .exact(typedExact("Lock", "Lock", TITLE))),
                Arguments.of("typed units",
                        evidence().matched(1, 2),
                        evidence().matched(1, 2).originalUnits(0)),
                Arguments.of("any exact",
                        evidence().exact(aliasExact("Lock", "lock", BODY)),
                        evidence().phraseMatched().bestField(LexicalField.A)),
                Arguments.of("same case before typed text",
                        evidence().exact(aliasExact("Lock", "Lock", BODY)),
                        evidence().exact(typedExact("Lock", "lock", TITLE))),
                Arguments.of("typed text before source",
                        evidence().exact(typedExact("Lock", "Lock", BODY)),
                        evidence().exact(aliasExact("Lock", "Lock", TITLE))),
                Arguments.of("title before heading",
                        evidence().exact(typedExact("Lock", "Lock", TITLE)),
                        evidence().exact(typedExact("Lock", "Lock", HEADING))),
                Arguments.of("heading before body",
                        evidence().exact(typedExact("Lock", "Lock", HEADING)),
                        evidence().exact(typedExact("Lock", "Lock", BODY))),
                Arguments.of("phrase",
                        evidence().phraseMatched(),
                        evidence().bestField(LexicalField.A)),
                Arguments.of("field",
                        evidence().bestField(LexicalField.A),
                        evidence().bestField(LexicalField.D).ftsRank(9)),
                Arguments.of("some field before no field",
                        evidence().bestField(LexicalField.CODE),
                        evidence()),
                Arguments.of("full text rank",
                        evidence().ftsRank(0.2),
                        evidence().ftsRank(0.1)));
    }

    @Test
    void rankAndCut_ShouldUseContentId_WhenEveryKeyIsEqual() {
        List<RetrievalCandidate> result = policy.rankAndCut(
                List.of(evidence().candidate(STRONGER), evidence().candidate(WEAKER)));

        assertThat(result).extracting(RetrievalCandidate::contentId)
                .containsExactly(WEAKER, STRONGER);
    }

    @Test
    void rankAndCut_ShouldKeepOnlyBestCandidates_WhenThereAreMoreThanTheLimit() {
        LexicalRankingPolicy small = new LexicalRankingPolicy(new RetrievalConfig(
                "test", 2, 0.5, 50, 0.8, 60, 1, 1, 0.3, 0.7, 0.5, 0.0, Set.of(), Set.of(),
                RankingConfig.current()));
        RetrievalCandidate best = evidence().matched(2, 2).candidate(new UUID(0, 3));
        RetrievalCandidate middle = evidence().matched(1, 2).candidate(new UUID(0, 2));
        RetrievalCandidate last = evidence().candidate(new UUID(0, 1));

        List<RetrievalCandidate> result = small.rankAndCut(List.of(last, middle, best));

        assertThat(result).containsExactly(best, middle);
    }
}
