package vn.io.ajarline.evaluation.model;

import org.junit.jupiter.api.Test;
import vn.io.ajarline.retrieval.contract.SearchPolicy;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EvaluationReportTest {

    @Test
    void from_ShouldRoundTheNumbersToFourDigits_WhenTheRunIsScored() {
        CaseScore score = new CaseScore.Scored(
                "case-1", QueryFamily.EXACT, SearchPolicy.S1,
                0.123456, null, 0.5, List.of(), 3, true);

        EvaluationReport.CaseResult row = EvaluationReport.CaseResult.from(score);

        assertThat(row.caseId()).isEqualTo("case-1");
        assertThat(row.family()).isEqualTo(QueryFamily.EXACT);
        assertThat(row.policy()).isEqualTo(SearchPolicy.S1);
        assertThat(row.excluded()).isFalse();
        assertThat(row.reason()).isNull();
        assertThat(row.ndcg()).isEqualTo(0.1235);
        assertThat(row.recall()).isNull();
        assertThat(row.mrr()).isEqualTo(0.5);
        assertThat(row.unjudged()).isEqualTo(3);
        assertThat(row.nonEmptyOnNoResult()).isTrue();
    }

    @Test
    void from_ShouldKeepTheReasonAndNoNumbers_WhenTheRunIsExcluded() {
        CaseScore score = new CaseScore.Excluded(
                "case-2", QueryFamily.NO_RESULT, SearchPolicy.S5, "Degraded search.");

        EvaluationReport.CaseResult row = EvaluationReport.CaseResult.from(score);

        assertThat(row.excluded()).isTrue();
        assertThat(row.reason()).isEqualTo("Degraded search.");
        assertThat(row.ndcg()).isNull();
        assertThat(row.recall()).isNull();
        assertThat(row.mrr()).isNull();
        assertThat(row.unjudged()).isNull();
        assertThat(row.nonEmptyOnNoResult()).isNull();
    }

    @Test
    void caseResult_ShouldRejectMissingFields_WhenAnIdentifyingFieldIsNull() {
        assertThatThrownBy(() -> new EvaluationReport.CaseResult(
                null, QueryFamily.EXACT, SearchPolicy.S1,
                false, null, null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EvaluationReport.CaseResult(
                "case-1", null, SearchPolicy.S1,
                false, null, null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EvaluationReport.CaseResult(
                "case-1", QueryFamily.EXACT, null,
                false, null, null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
