package vn.io.ajarline.retrieval.ranking;

import vn.io.ajarline.learning.contract.LearningPosition;
import vn.io.ajarline.retrieval.query.QuerySignal;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What the ranking rules of one search know besides the candidate. It is read before
 * ranking, so every candidate sees the same data and the same time.
 *
 * @param positions public hierarchy positions by content id; empty when not read
 * @param freshness how new an item is, by content id; empty when not read
 * @param now the time that ages are measured from; null when no age is needed
 */
public record RankingContext(
        List<QuerySignal> signals,
        Map<UUID, LearningPosition> positions,
        Map<UUID, Instant> freshness,
        Instant now
) {

    public RankingContext {
        signals = List.copyOf(signals);
        positions = Map.copyOf(positions);
        freshness = Map.copyOf(freshness);
        if (now == null && !freshness.isEmpty()) {
            throw new IllegalArgumentException("An age needs the time to measure from.");
        }
    }

    /** The context of a ranking that reads no data. */
    public static RankingContext forS4(List<QuerySignal> signals) {
        return new RankingContext(signals, Map.of(), Map.of(), null);
    }

    public static RankingContext forS5(
            List<QuerySignal> signals,
            Map<UUID, LearningPosition> positions,
            Map<UUID, Instant> freshness,
            Instant now) {
        return new RankingContext(signals, positions, freshness, now);
    }

    public boolean hasSignal(QuerySignal.Type type) {
        return signals.stream().anyMatch(signal -> signal.type() == type);
    }
}
