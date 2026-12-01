package vn.io.ajarline.retrieval.ranking;

import vn.io.ajarline.retrieval.model.Adjustment;
import vn.io.ajarline.retrieval.model.RankingConfig;
import vn.io.ajarline.retrieval.model.RankingRuleName;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.query.QuerySignal;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Moves newer items up when the query asks for something new. The adjustment halves
 * each time the age grows by one half-life.
 */
public final class FreshnessRule implements RankingRule {

    private final RankingConfig weights;

    public FreshnessRule(RetrievalConfig config) {
        this.weights = config.ranking();
    }

    @Override
    public Optional<Adjustment> adjust(
            RetrievalCandidate candidate, RankingContext context) {
        if (!context.hasSignal(QuerySignal.Type.TIME)) {
            return Optional.empty();
        }
        Instant freshAt = context.freshness().get(candidate.contentId());
        if (freshAt == null) {
            return Optional.empty();
        }
        Duration age = Duration.between(freshAt, context.now());
        // A source clock can be ahead. Such an item counts as new, not as more than new.
        if (age.isNegative()) {
            age = Duration.ZERO;
        }
        double halfLives = seconds(age) / seconds(weights.timeHalfLife());
        double value = weights.timeWeight() * Math.pow(0.5, halfLives);
        // A very old item gives exactly zero.
        return value > 0
                ? Optional.of(new Adjustment(
                        RankingRuleName.FRESHNESS, value, "age %dd".formatted(age.toDays())))
                : Optional.empty();
    }

    private static double seconds(Duration duration) {
        return duration.toSeconds() + duration.toNanosPart() / 1e9;
    }
}
