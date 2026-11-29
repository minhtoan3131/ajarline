package vn.io.ajarline.retrieval.lexical;

import org.junit.jupiter.api.Test;
import vn.io.ajarline.retrieval.model.ExactHit;
import vn.io.ajarline.retrieval.model.FtsHit;
import vn.io.ajarline.retrieval.model.LexicalEvidence;
import vn.io.ajarline.retrieval.model.LexicalField;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.query.ExpressionSourceKind;
import vn.io.ajarline.retrieval.query.SearchProbes;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static vn.io.ajarline.retrieval.model.LexicalHitFixture.exactHit;
import static vn.io.ajarline.retrieval.model.LexicalHitFixture.ftsHit;

class LexicalEvidenceAggregatorTest {

    private static final UUID FIRST = new UUID(0, 1);
    private static final UUID SECOND = new UUID(0, 2);

    private final LexicalEvidenceAggregator aggregator = new LexicalEvidenceAggregator();

    @Test
    void aggregate_ShouldReturnOneCandidatePerContent_WhenHitsComeFromBothLookups() {
        List<FtsHit> fts = List.of(
                ftsHit(FIRST, SearchProbes.FtsProbe.Type.UNIT, 0, 0.1, LexicalField.A));
        List<ExactHit> exact = List.of(
                exactHit(FIRST, "word0", "word0", ExpressionSourceKind.TITLE, false, 0),
                exactHit(SECOND, "C++", "C++", ExpressionSourceKind.TITLE, false, 1));

        List<RetrievalCandidate> result = aggregator.aggregate(2, fts, exact);

        assertThat(result).extracting(RetrievalCandidate::contentId)
                .containsExactly(FIRST, SECOND);
        assertThat(result.getFirst().evidence().matchedUnits()).containsExactly(0);
        assertThat(result.getLast().evidence().matchedUnits()).containsExactly(1);
        assertThat(result.getLast().evidence().bestField()).isNull();
    }

    @Test
    void aggregate_ShouldNotCountUnit_WhenItMatchesInCodeOnly() {
        List<FtsHit> fts = List.of(ftsHit(
                FIRST, SearchProbes.FtsProbe.Type.UNIT, 0, 0, LexicalField.CODE));
        List<ExactHit> exact = List.of(exactHit(
                FIRST, "word1", "word1", ExpressionSourceKind.CODE_BLOCK, false, 1));

        LexicalEvidence evidence = onlyEvidence(2, fts, exact);

        assertThat(evidence.matchedUnits()).isEmpty();
        assertThat(evidence.originalUnits()).isEmpty();
        assertThat(evidence.bestField()).isEqualTo(LexicalField.CODE);
        assertThat(evidence.exactHits()).hasSize(1);
    }

    @Test
    void aggregate_ShouldCountUnit_WhenExactMatchIsOutsideCode() {
        List<FtsHit> fts = List.of(ftsHit(
                FIRST, SearchProbes.FtsProbe.Type.UNIT, 0, 0, LexicalField.CODE));
        List<ExactHit> exact = List.of(exactHit(
                FIRST, "word0", "word0", ExpressionSourceKind.INLINE_CODE, false, 0));

        LexicalEvidence evidence = onlyEvidence(1, fts, exact);

        assertThat(evidence.quality()).isEqualTo(1.0);
    }

    @Test
    void aggregate_ShouldNotCountAsOriginal_WhenUnitMatchesThroughAlias() {
        List<FtsHit> fts = List.of(ftsHit(
                FIRST, SearchProbes.FtsProbe.Type.ALIAS, 0, 0.1, LexicalField.D));
        List<ExactHit> exact = List.of(exactHit(
                FIRST, "other", "other", ExpressionSourceKind.TITLE, true, 1));

        LexicalEvidence evidence = onlyEvidence(2, fts, exact);

        assertThat(evidence.matchedUnits()).containsExactlyInAnyOrder(0, 1);
        assertThat(evidence.originalUnits()).isEmpty();
    }

    @Test
    void aggregate_ShouldMarkPhrase_WhenQuotedPhraseMatchesOutsideCode() {
        List<FtsHit> fts = List.of(ftsHit(
                FIRST, SearchProbes.FtsProbe.Type.QUOTED_PHRASE, 0, 0.1, LexicalField.D));

        assertThat(onlyEvidence(1, fts, List.of()).phraseMatched()).isTrue();
    }

    @Test
    void aggregate_ShouldGiveSameResult_WhenHitsAreInAnotherOrder() {
        List<FtsHit> fts = List.of(
                ftsHit(FIRST, SearchProbes.FtsProbe.Type.UNIT, 0, 0.1, LexicalField.D),
                ftsHit(SECOND, SearchProbes.FtsProbe.Type.UNIT, 0, 0.2, LexicalField.C),
                ftsHit(FIRST, SearchProbes.FtsProbe.Type.UNIT, 1, 0.3, LexicalField.B));
        List<ExactHit> exact = List.of(
                exactHit(FIRST, "word0", "word0", ExpressionSourceKind.BODY, false, 0),
                exactHit(FIRST, "word1", "word1", ExpressionSourceKind.TITLE, false, 1));

        List<RetrievalCandidate> result = aggregator.aggregate(2, fts, exact);
        List<RetrievalCandidate> reversed =
                aggregator.aggregate(2, fts.reversed(), exact.reversed());

        assertThat(reversed).isEqualTo(result);
        assertThat(result.getFirst().evidence().bestField()).isEqualTo(LexicalField.B);
        assertThat(result.getFirst().evidence().ftsRank()).isCloseTo(0.4, within(1e-9));
    }

    private LexicalEvidence onlyEvidence(
            int totalUnits, List<FtsHit> fts, List<ExactHit> exact) {
        List<RetrievalCandidate> result = aggregator.aggregate(totalUnits, fts, exact);
        assertThat(result).hasSize(1);
        return result.getFirst().evidence();
    }
}
