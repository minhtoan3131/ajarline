package vn.io.ajarline.retrieval.ranking;

import vn.io.ajarline.learning.contract.LearningPosition;
import vn.io.ajarline.retrieval.model.Adjustment;
import vn.io.ajarline.retrieval.model.RankingConfig;
import vn.io.ajarline.retrieval.model.RankingRuleName;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.query.QuerySignal;

import java.util.Optional;

/**
 * Moves the starting points of learning up when the query asks to learn: a Series, the
 * first Module of a Series and the first Article of a Module.
 */
public final class LearningRule implements RankingRule {

    private final RankingConfig weights;

    public LearningRule(RetrievalConfig config) {
        this.weights = config.ranking();
    }

    @Override
    public Optional<Adjustment> adjust(
            RetrievalCandidate candidate, RankingContext context) {
        if (!context.hasSignal(QuerySignal.Type.LEARNING)) {
            return Optional.empty();
        }
        LearningPosition place = context.positions().get(candidate.contentId());
        if (place == null) {
            return Optional.empty();
        }
        double weight = weightOf(place);
        // A weight can be zero. Then there is no adjustment.
        return weight > 0
                ? Optional.of(new Adjustment(
                        RankingRuleName.LEARNING, weight, describe(place)))
                : Optional.empty();
    }

    private double weightOf(LearningPosition place) {
        return switch (place.level()) {
            case SERIES -> weights.learningSeriesWeight();
            case MODULE -> place.position() == 1 ? weights.learningFirstModuleWeight() : 0;
            case ARTICLE -> place.position() == 1 ? weights.learningFirstArticleWeight() : 0;
        };
    }

    private static String describe(LearningPosition place) {
        return place.position() == null
                ? place.level().name()
                : "%s position %d".formatted(place.level(), place.position());
    }
}
