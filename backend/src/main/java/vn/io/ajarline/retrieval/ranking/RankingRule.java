package vn.io.ajarline.retrieval.ranking;

import vn.io.ajarline.retrieval.model.Adjustment;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;

import java.util.Optional;

/**
 * One reason to move a candidate. A rule does not know the other rules and reads no
 * data. Everything it may need from outside the candidate is in the context.
 */
public interface RankingRule {

    /** Returns empty when this rule does not change the candidate. */
    Optional<Adjustment> adjust(RetrievalCandidate candidate, RankingContext context);
}
