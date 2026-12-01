package vn.io.ajarline.retrieval.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RankingConfigTest {

    @Test
    void current_ShouldReturnStartingValues_WhenCalled() {
        assertThat(RankingConfig.current())
                .isEqualTo(new RankingConfig(0.75, 1.25, 0.10, 0.07, 0.04, 0.02));
    }

    @Test
    void create_ShouldAccept_WhenBothFactorLimitsAreOne() {
        Values values = new Values();
        values.minFactor = 1;
        values.maxFactor = 1;

        assertThatCode(values::create).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -0.1, 1.01, Double.NaN})
    void create_ShouldReject_WhenMinFactorIsOutOfRange(double factor) {
        assertRejected(values -> values.minFactor = factor);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.99, Double.NaN, Double.POSITIVE_INFINITY})
    void create_ShouldReject_WhenMaxFactorIsOutOfRange(double factor) {
        assertRejected(values -> values.maxFactor = factor);
    }

    @Test
    void create_ShouldReject_WhenTwoExactWeightsAreEqual() {
        assertRejected(values -> values.section = values.title);
        assertRejected(values -> values.loose = values.section);
        assertRejected(values -> values.alias = values.loose);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -0.01, Double.NaN})
    void create_ShouldReject_WhenAliasWeightIsNotPositive(double weight) {
        assertRejected(values -> values.alias = weight);
    }

    @ParameterizedTest
    @ValueSource(doubles = {Double.NaN, Double.POSITIVE_INFINITY})
    void create_ShouldReject_WhenTitleWeightIsNotFinite(double weight) {
        assertRejected(values -> values.title = weight);
    }

    private static void assertRejected(Consumer<Values> change) {
        Values values = new Values();
        change.accept(values);

        assertThatThrownBy(values::create).isInstanceOf(IllegalArgumentException.class);
    }

    /** A valid set of values. A test changes one of them. */
    private static final class Values {

        private double minFactor = 0.75;
        private double maxFactor = 1.25;
        private double title = 0.10;
        private double section = 0.07;
        private double loose = 0.04;
        private double alias = 0.02;

        private RankingConfig create() {
            return new RankingConfig(minFactor, maxFactor, title, section, loose, alias);
        }
    }
}
