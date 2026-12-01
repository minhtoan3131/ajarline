package vn.io.ajarline.retrieval.ranking;

import vn.io.ajarline.retrieval.model.Adjustment;
import vn.io.ajarline.retrieval.model.RankingRuleName;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.query.QuerySignal;

import java.util.Optional;

/**
 * Counts the exact match of a candidate one more time when the query is an exact lookup.
 */
public final class ExactLookupRule implements RankingRule {

    private final ExactEvidenceRule exactEvidence;

    public ExactLookupRule(ExactEvidenceRule exactEvidence) {
        this.exactEvidence = exactEvidence;
    }

    @Override
    public Optional<Adjustment> adjust(
            RetrievalCandidate candidate, RankingContext context) {
        if (!context.hasSignal(QuerySignal.Type.EXACT_LOOKUP)) {
            return Optional.empty();
        }
        return exactEvidence.adjust(candidate, context)
                .map(found -> new Adjustment(
                        RankingRuleName.EXACT_LOOKUP, found.value(), found.evidence()));
    }
}
