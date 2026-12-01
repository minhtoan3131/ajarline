package vn.io.ajarline.retrieval.ranking;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import vn.io.ajarline.learning.contract.LearningPosition;
import vn.io.ajarline.retrieval.model.Adjustment;
import vn.io.ajarline.retrieval.model.RankingRuleName;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.model.SemanticEvidence;
import vn.io.ajarline.retrieval.query.QuerySignal;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class LearningRuleTest {

    private static final UUID ID = new UUID(0, 1);
    private static final RetrievalCandidate CANDIDATE =
            RetrievalCandidate.semantic(ID, new SemanticEvidence(0, 1, 0.9));
    private static final List<QuerySignal> LEARNING =
            List.of(new QuerySignal(QuerySignal.Type.LEARNING, "học"));

    private final LearningRule rule = new LearningRule(RetrievalConfig.current());

    @ParameterizedTest
    @CsvSource(nullValues = "none", value = {
            "SERIES,  none, 0.10, SERIES",
            "MODULE,  1,    0.08, MODULE position 1",
            "ARTICLE, 1,    0.05, ARTICLE position 1"
    })
    void adjust_ShouldAddTheWeightOfTheLevel_WhenItemIsAStartingPoint(
            LearningPosition.Level level, Integer position,
            double weight, String evidence) {
        assertThat(rule.adjust(CANDIDATE, at(LEARNING, level, position)))
                .contains(new Adjustment(RankingRuleName.LEARNING, weight, evidence));
    }

    @ParameterizedTest
    @CsvSource({"MODULE, 2", "ARTICLE, 2"})
    void adjust_ShouldAddNothing_WhenItemIsNotFirst(
            LearningPosition.Level level, int position) {
        assertThat(rule.adjust(CANDIDATE, at(LEARNING, level, position))).isEmpty();
    }

    @Test
    void adjust_ShouldAddNothing_WhenItemHasNoPosition() {
        RankingContext context =
                RankingContext.forS5(LEARNING, Map.of(), Map.of(), null);

        assertThat(rule.adjust(CANDIDATE, context)).isEmpty();
    }

    @Test
    void adjust_ShouldAddNothing_WhenQueryDoesNotAskToLearn() {
        RankingContext context =
                at(List.of(), LearningPosition.Level.SERIES, null);

        assertThat(rule.adjust(CANDIDATE, context)).isEmpty();
    }

    private static RankingContext at(
            List<QuerySignal> signals, LearningPosition.Level level, Integer position) {
        return RankingContext.forS5(
                signals, Map.of(ID, new LearningPosition(level, position)), Map.of(), null);
    }
}
