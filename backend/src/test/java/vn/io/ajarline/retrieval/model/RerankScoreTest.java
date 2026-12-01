package vn.io.ajarline.retrieval.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static vn.io.ajarline.retrieval.model.RankingRuleName.EXACT_EVIDENCE;

class RerankScoreTest {

    @ParameterizedTest
    @ValueSource(doubles = {0, Double.NaN, Double.POSITIVE_INFINITY})
    void createAdjustment_ShouldReject_WhenValueChangesNothingOrIsNotANumber(double value) {
        assertThatThrownBy(() -> new Adjustment(EXACT_EVIDENCE, value, "TITLE"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void createAdjustment_ShouldReject_WhenEvidenceIsBlank(String evidence) {
        assertThatThrownBy(() -> new Adjustment(EXACT_EVIDENCE, 0.1, evidence))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void createAdjustment_ShouldReject_WhenRuleIsMissing() {
        assertThatThrownBy(() -> new Adjustment(null, 0.1, "TITLE"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -0.1, 1.01, Double.NaN})
    void create_ShouldReject_WhenBaseIsOutOfRange(double base) {
        assertThatThrownBy(() -> new RerankScore(base, List.of(), 1, base))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -1, Double.NaN, Double.POSITIVE_INFINITY})
    void create_ShouldReject_WhenFactorIsNotPositive(double factor) {
        assertThatThrownBy(() -> new RerankScore(0.5, List.of(), factor, 0.5 * factor))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void create_ShouldReject_WhenFinalScoreIsNotBaseTimesFactor() {
        assertThatThrownBy(() -> new RerankScore(0.5, List.of(), 1.25, 0.5))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void create_ShouldKeepOwnCopy_WhenCallerChangesTheList() {
        List<Adjustment> adjustments = new ArrayList<>();
        RerankScore score = new RerankScore(0.5, adjustments, 1, 0.5);

        adjustments.add(new Adjustment(EXACT_EVIDENCE, 0.1, "TITLE"));

        assertThat(score.adjustments()).isEmpty();
    }
}
