package vn.io.ajarline.evaluation.model;

import vn.io.ajarline.retrieval.contract.SearchPolicy;

import java.time.Duration;
import java.util.List;

/**
 * How long the runs of one policy took. It uses the nearest-rank percentile.
 */
public record LatencySummary(SearchPolicy policy, int runs, double p50Millis, double p95Millis) {

    public static LatencySummary of(SearchPolicy policy, List<Duration> latencies) {
        if (latencies.isEmpty()) {
            throw new IllegalArgumentException("latencies must not be empty.");
        }
        List<Long> sorted = latencies.stream().map(Duration::toNanos).sorted().toList();
        return new LatencySummary(
                policy,
                sorted.size(),
                millis(percentile(sorted, 50)),
                millis(percentile(sorted, 95)));
    }

    private static long percentile(List<Long> sorted, int percent) {
        int rank = (percent * sorted.size() + 99) / 100;
        return sorted.get(Math.max(rank, 1) - 1);
    }

    private static double millis(long nanos) {
        return EvaluationMetrics.round(nanos / 1_000_000.0);
    }
}
