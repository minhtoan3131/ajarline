package vn.io.ajarline.retrieval.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.Set;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RankingConfigTest {

    @Test
    void current_ShouldReturnStartingValues_WhenCalled() {
        RankingConfig config = RankingConfig.current();

        assertThat(config.minFactor()).isEqualTo(0.75);
        assertThat(config.maxFactor()).isEqualTo(1.25);
        assertThat(config.exactTitleWeight()).isEqualTo(0.10);
        assertThat(config.exactSectionWeight()).isEqualTo(0.07);
        assertThat(config.exactLooseWeight()).isEqualTo(0.04);
        assertThat(config.exactAliasWeight()).isEqualTo(0.02);
        assertThat(config.learningSeriesWeight()).isEqualTo(0.10);
        assertThat(config.learningFirstModuleWeight()).isEqualTo(0.08);
        assertThat(config.learningFirstArticleWeight()).isEqualTo(0.05);
        assertThat(config.timeWeight()).isEqualTo(0.15);
        assertThat(config.timeHalfLife()).isEqualTo(Duration.ofDays(30));
        assertThat(config.learningPhrases()).contains("từ đầu", "người mới", "beginner");
        assertThat(config.timePhrases()).contains("mới nhất", "mới", "latest");
        assertThat(config.exactLookupMaxUnits()).isEqualTo(3);
    }

    @Test
    void create_ShouldAccept_WhenValuesAreAtTheirLimits() {
        Values values = new Values();
        values.minFactor = 1;
        values.maxFactor = 1;
        values.series = 0;
        values.firstModule = 0;
        values.firstArticle = 0;
        values.time = 0;
        values.maxUnits = 1;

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

    @ParameterizedTest
    @ValueSource(doubles = {-0.01, Double.NaN, Double.POSITIVE_INFINITY})
    void create_ShouldReject_WhenASignalWeightIsNegativeOrNotFinite(double weight) {
        assertRejected(values -> values.series = weight);
        assertRejected(values -> values.firstModule = weight);
        assertRejected(values -> values.firstArticle = weight);
        assertRejected(values -> values.time = weight);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void create_ShouldReject_WhenHalfLifeIsNotPositive(long days) {
        assertRejected(values -> values.halfLife = Duration.ofDays(days));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "Mới", "từ  đầu"})
    void create_ShouldReject_WhenAPhraseIsNotNormalized(String phrase) {
        assertRejected(values -> values.learning = Set.of(phrase));
        assertRejected(values -> values.timeWords = Set.of(phrase));
    }

    @Test
    void create_ShouldReject_WhenAPhraseListIsEmpty() {
        assertRejected(values -> values.learning = Set.of());
        assertRejected(values -> values.timeWords = Set.of());
    }

    @Test
    void create_ShouldReject_WhenAPhraseIsInBothLists() {
        assertRejected(values -> values.timeWords = values.learning);
    }

    @Test
    void create_ShouldReject_WhenNoUnitIsAllowedForAnExactLookup() {
        assertRejected(values -> values.maxUnits = 0);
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
        private double series = 0.10;
        private double firstModule = 0.08;
        private double firstArticle = 0.05;
        private double time = 0.15;
        private Duration halfLife = Duration.ofDays(30);
        private Set<String> learning = Set.of("học");
        private Set<String> timeWords = Set.of("mới");
        private int maxUnits = 3;

        private RankingConfig create() {
            return new RankingConfig(minFactor, maxFactor, title, section, loose, alias,
                    series, firstModule, firstArticle, time, halfLife,
                    learning, timeWords, maxUnits);
        }
    }
}
