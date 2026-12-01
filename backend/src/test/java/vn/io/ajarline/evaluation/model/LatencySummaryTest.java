package vn.io.ajarline.evaluation.model;

import org.junit.jupiter.api.Test;
import vn.io.ajarline.retrieval.contract.SearchPolicy;

import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LatencySummaryTest {

    @Test
    void of_ShouldUseTheNearestRank_WhenTenRunsAreGiven() {
        List<Duration> latencies = IntStream.rangeClosed(1, 10)
                .mapToObj(Duration::ofMillis)
                .toList();

        LatencySummary summary = LatencySummary.of(SearchPolicy.S1, latencies);

        assertThat(summary.runs()).isEqualTo(10);
        assertThat(summary.p50Millis()).isEqualTo(5.0);
        assertThat(summary.p95Millis()).isEqualTo(10.0);
    }

    @Test
    void of_ShouldSortTheValues_WhenTheyAreNotInOrder() {
        List<Duration> latencies = List.of(
                Duration.ofMillis(30), Duration.ofMillis(10), Duration.ofMillis(20));

        LatencySummary summary = LatencySummary.of(SearchPolicy.S0, latencies);

        assertThat(summary.p50Millis()).isEqualTo(20.0);
        assertThat(summary.p95Millis()).isEqualTo(30.0);
    }

    @Test
    void of_ShouldUseTheOnlyValue_WhenOneRunIsGiven() {
        LatencySummary summary = LatencySummary.of(SearchPolicy.S5, List.of(Duration.ofMillis(7)));

        assertThat(summary.p50Millis()).isEqualTo(7.0);
        assertThat(summary.p95Millis()).isEqualTo(7.0);
    }

    @Test
    void of_ShouldReject_WhenNoRunIsGiven() {
        assertThatThrownBy(() -> LatencySummary.of(SearchPolicy.S1, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
