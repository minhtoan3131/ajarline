package vn.io.ajarline.retrieval.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RetrievalConfigTest {

    @Test
    void current_ShouldReturnStartingValues_WhenCalled() {
        RetrievalConfig config = RetrievalConfig.current();

        assertThat(config.version()).isEqualTo("m1-uncalibrated-2");
        assertThat(config.lexicalCandidateLimit()).isEqualTo(50);
        assertThat(config.lexicalQualityThreshold()).isEqualTo(0.5);
        assertThat(config.semanticCandidateLimit()).isEqualTo(50);
        assertThat(config.semanticSimilarityThreshold()).isBetween(0.0, 1.0);
        assertThat(config.lowInformationWords()).contains("là", "gì", "the");
        assertThat(config.genericTechnicalExpressions()).contains("java", "http");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void create_ShouldReject_WhenVersionIsBlank(String version) {
        assertThatThrownBy(() ->
                new RetrievalConfig(version, 50, 0.5, 50, 0.8, Set.of(), Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void create_ShouldReject_WhenLimitIsNotPositive(int limit) {
        assertThatThrownBy(() ->
                new RetrievalConfig("v", limit, 0.5, 50, 0.8, Set.of(), Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() ->
                new RetrievalConfig("v", 50, 0.5, limit, 0.8, Set.of(), Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -0.1, 1.01, Double.NaN})
    void create_ShouldReject_WhenThresholdIsOutOfRange(double threshold) {
        assertThatThrownBy(() ->
                new RetrievalConfig("v", 50, threshold, 50, 0.8, Set.of(), Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() ->
                new RetrievalConfig("v", 50, 0.5, 50, threshold, Set.of(), Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Java", " java"})
    void create_ShouldReject_WhenWordIsNotNormalized(String word) {
        assertThatThrownBy(() ->
                new RetrievalConfig("v", 50, 0.5, 50, 0.8, Set.of(word), Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() ->
                new RetrievalConfig("v", 50, 0.5, 50, 0.8, Set.of(), Set.of(word)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void create_ShouldReject_WhenWordSetIsMissing() {
        assertThatThrownBy(() ->
                new RetrievalConfig("v", 50, 0.5, 50, 0.8, null, Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void create_ShouldKeepOwnCopy_WhenCallerChangesTheSet() {
        Set<String> words = new HashSet<>(Set.of("là"));
        RetrievalConfig config =
                new RetrievalConfig("v", 50, 0.5, 50, 0.8, words, Set.of());

        words.add("gì");

        assertThat(config.lowInformationWords()).containsExactly("là");
    }
}
