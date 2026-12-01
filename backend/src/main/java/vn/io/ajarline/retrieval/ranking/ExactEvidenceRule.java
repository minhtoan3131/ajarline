package vn.io.ajarline.retrieval.ranking;

import vn.io.ajarline.retrieval.model.Adjustment;
import vn.io.ajarline.retrieval.model.ExactHit;
import vn.io.ajarline.retrieval.model.LexicalEvidence;
import vn.io.ajarline.retrieval.model.RankingConfig;
import vn.io.ajarline.retrieval.model.RankingRuleName;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;

import java.util.Comparator;
import java.util.Optional;
import java.util.Set;

/**
 * Moves a candidate up by the strength of its best exact match.
 *
 * <p>Many hits never add up. A generic term and a hit in a code block count for
 * nothing. The type, date and hierarchy position of the content are never used.</p>
 */
public final class ExactEvidenceRule implements RankingRule {

    private final RankingConfig weights;
    private final Set<String> genericTechnicalExpressions;

    public ExactEvidenceRule(RetrievalConfig config) {
        this.weights = config.ranking();
        this.genericTechnicalExpressions = config.genericTechnicalExpressions();
    }

    @Override
    public Optional<Adjustment> adjust(
            RetrievalCandidate candidate, RankingContext context) {
        LexicalEvidence lexical = candidate.lexical();
        if (lexical == null) {
            return Optional.empty();
        }
        // The first of two equal hits wins. The hits have a fixed order.
        return lexical.exactHits().stream()
                .filter(hit -> weightOf(hit) > 0)
                .max(Comparator.comparingDouble(this::weightOf))
                .map(hit -> new Adjustment(
                        RankingRuleName.EXACT_EVIDENCE, weightOf(hit), describe(hit)));
    }

    private double weightOf(ExactHit hit) {
        if (genericTechnicalExpressions.contains(hit.caseFolded())) {
            return 0;
        }
        return switch (hit.sourceKind()) {
            case TITLE -> strongSourceWeight(hit, weights.exactTitleWeight());
            case HEADING, TOPIC, INLINE_CODE ->
                    strongSourceWeight(hit, weights.exactSectionWeight());
            case BODY -> !hit.lookup().fromAlias() && hit.isSameCase()
                    ? weights.exactLooseWeight()
                    : 0;
            case CODE_BLOCK -> 0;
        };
    }

    private double strongSourceWeight(ExactHit hit, double typedSameCaseWeight) {
        if (hit.lookup().fromAlias()) {
            return weights.exactAliasWeight();
        }
        return hit.isSameCase() ? typedSameCaseWeight : weights.exactLooseWeight();
    }

    private static String describe(ExactHit hit) {
        return "%s %s%s \"%s\"".formatted(
                hit.sourceKind(),
                hit.isSameCase() ? "same-case" : "other-case",
                hit.lookup().fromAlias() ? " alias" : "",
                hit.normalized());
    }
}
