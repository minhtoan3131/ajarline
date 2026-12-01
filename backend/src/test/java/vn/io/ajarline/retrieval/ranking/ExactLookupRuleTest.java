package vn.io.ajarline.retrieval.ranking;

import org.junit.jupiter.api.Test;
import vn.io.ajarline.retrieval.model.Adjustment;
import vn.io.ajarline.retrieval.model.RankingRuleName;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.query.ExpressionSourceKind;
import vn.io.ajarline.retrieval.query.QuerySignal;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.io.ajarline.retrieval.model.LexicalEvidenceTestBuilder.evidence;
import static vn.io.ajarline.retrieval.model.LexicalHitFixture.CONTENT_ID;
import static vn.io.ajarline.retrieval.model.LexicalHitFixture.typedExact;

class ExactLookupRuleTest {

    private static final RankingContext LOOKUP = RankingContext.forS4(
            List.of(new QuerySignal(QuerySignal.Type.EXACT_LOOKUP, "tryLock")));

    private final ExactLookupRule rule =
            new ExactLookupRule(new ExactEvidenceRule(RetrievalConfig.current()));

    @Test
    void adjust_ShouldRepeatTheExactWeight_WhenQueryIsAnExactLookup() {
        assertThat(rule.adjust(matchIn(ExpressionSourceKind.TITLE), LOOKUP))
                .contains(new Adjustment(
                        RankingRuleName.EXACT_LOOKUP, 0.10,
                        "TITLE same-case \"tryLock\""));
    }

    @Test
    void adjust_ShouldAddNothing_WhenTheMatchIsInACodeBlock() {
        assertThat(rule.adjust(matchIn(ExpressionSourceKind.CODE_BLOCK), LOOKUP))
                .isEmpty();
    }

    @Test
    void adjust_ShouldAddNothing_WhenQueryIsNotAnExactLookup() {
        assertThat(rule.adjust(
                matchIn(ExpressionSourceKind.TITLE), RankingContext.forS4(List.of())))
                .isEmpty();
    }

    private static RetrievalCandidate matchIn(ExpressionSourceKind source) {
        return evidence()
                .exact(typedExact("tryLock", "tryLock", source, 0))
                .candidate(CONTENT_ID);
    }
}
