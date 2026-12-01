package vn.io.ajarline.retrieval.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RetrievalConfigTest {

    @Test
    void current_ShouldReturnStartingValues_WhenCalled() {
        RetrievalConfig config = RetrievalConfig.current();

        assertThat(config.version()).isEqualTo("m1-uncalibrated-4");
        assertThat(config.lexicalCandidateLimit()).isEqualTo(50);
        assertThat(config.lexicalQualityThreshold()).isEqualTo(0.5);
        assertThat(config.semanticCandidateLimit()).isEqualTo(50);
        assertThat(config.semanticSimilarityThreshold()).isBetween(0.0, 1.0);
        assertThat(config.rrfK()).isEqualTo(60);
        assertThat(config.lexicalRrfWeight()).isEqualTo(1.0);
        assertThat(config.semanticRrfWeight()).isEqualTo(1.0);
        assertThat(config.combinedLexicalFloor()).isEqualTo(0.3);
        assertThat(config.combinedSemanticFloor())
                .isStrictlyBetween(0.0, config.semanticSimilarityThreshold());
        assertThat(config.combinedThreshold()).isEqualTo(0.5);
        assertThat(config.lowInformationWords()).contains("là", "gì", "the");
        assertThat(config.genericTechnicalExpressions()).contains("java", "http");
        assertThat(config.ranking()).isEqualTo(RankingConfig.current());
    }

    @Test
    void create_ShouldAccept_WhenEveryValueIsValid() {
        assertThatCode(() -> new Values().create()).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void create_ShouldReject_WhenVersionIsBlank(String version) {
        assertRejected(values -> values.version = version);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void create_ShouldReject_WhenLimitIsNotPositive(int limit) {
        assertRejected(values -> values.lexicalLimit = limit);
        assertRejected(values -> values.semanticLimit = limit);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -0.1, 1.01, Double.NaN})
    void create_ShouldReject_WhenThresholdIsOutOfRange(double threshold) {
        assertRejected(values -> values.lexicalThreshold = threshold);
        assertRejected(values -> values.semanticThreshold = threshold);
        assertRejected(values -> values.combinedThreshold = threshold);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void create_ShouldReject_WhenRrfKIsNotPositive(int k) {
        assertRejected(values -> values.rrfK = k);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -1, Double.NaN, Double.POSITIVE_INFINITY})
    void create_ShouldReject_WhenWeightIsNotPositive(double weight) {
        assertRejected(values -> values.lexicalWeight = weight);
        assertRejected(values -> values.semanticWeight = weight);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -0.1, 0.5, 0.6, Double.NaN})
    void create_ShouldReject_WhenLexicalFloorIsNotBelowItsThreshold(double floor) {
        assertRejected(values -> values.lexicalFloor = floor);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -0.1, 0.8, 0.9, Double.NaN})
    void create_ShouldReject_WhenSemanticFloorIsNotBelowItsThreshold(double floor) {
        assertRejected(values -> values.semanticFloor = floor);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Java", " java"})
    void create_ShouldReject_WhenWordIsNotNormalized(String word) {
        assertRejected(values -> values.lowInformationWords = Set.of(word));
        assertRejected(values -> values.genericExpressions = Set.of(word));
    }

    @Test
    void create_ShouldReject_WhenWordSetIsMissing() {
        assertRejected(values -> values.lowInformationWords = null);
    }

    @Test
    void create_ShouldReject_WhenRankingIsMissing() {
        assertRejected(values -> values.ranking = null);
    }

    @Test
    void create_ShouldKeepOwnCopy_WhenCallerChangesTheSet() {
        Set<String> words = new HashSet<>(Set.of("là"));
        Values values = new Values();
        values.lowInformationWords = words;
        RetrievalConfig config = values.create();

        words.add("gì");

        assertThat(config.lowInformationWords()).containsExactly("là");
    }

    private static void assertRejected(Consumer<Values> change) {
        Values values = new Values();
        change.accept(values);

        assertThatThrownBy(values::create).isInstanceOf(IllegalArgumentException.class);
    }

    /** A valid set of values. A test changes one of them. */
    private static final class Values {

        private String version = "v";
        private int lexicalLimit = 50;
        private double lexicalThreshold = 0.5;
        private int semanticLimit = 50;
        private double semanticThreshold = 0.8;
        private int rrfK = 60;
        private double lexicalWeight = 1;
        private double semanticWeight = 1;
        private double lexicalFloor = 0.3;
        private double semanticFloor = 0.7;
        private double combinedThreshold = 0.5;
        private Set<String> lowInformationWords = Set.of();
        private Set<String> genericExpressions = Set.of();
        private RankingConfig ranking = RankingConfig.current();

        private RetrievalConfig create() {
            return new RetrievalConfig(
                    version,
                    lexicalLimit,
                    lexicalThreshold,
                    semanticLimit,
                    semanticThreshold,
                    rrfK,
                    lexicalWeight,
                    semanticWeight,
                    lexicalFloor,
                    semanticFloor,
                    combinedThreshold,
                    lowInformationWords,
                    genericExpressions,
                    ranking);
        }
    }
}
