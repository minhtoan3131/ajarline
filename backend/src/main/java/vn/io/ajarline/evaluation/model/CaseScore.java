package vn.io.ajarline.evaluation.model;

import vn.io.ajarline.retrieval.contract.SearchPolicy;

import java.util.List;

/**
 * The score of one case run, or the reason that the run is not scored.
 */
public sealed interface CaseScore {

    String caseId();

    QueryFamily family();

    SearchPolicy policy();

    /**
     * A null number means "not applicable" for this case, not zero. For example, nDCG is not
     * applicable when no judgment is positive.
     *
     * @param unjudged how many of the first 10 results have no judgment
     * @param nonEmptyOnNoResult null unless the case expects no result
     */
    record Scored(
            String caseId,
            QueryFamily family,
            SearchPolicy policy,
            Double ndcg,
            Double recall,
            Double reciprocalRank,
            List<OrderingConstraint> orderingViolations,
            int unjudged,
            Boolean nonEmptyOnNoResult
    ) implements CaseScore {
    }

    /**
     * The search did not run the requested policy, so the run is not in its scores.
     */
    record Excluded(
            String caseId,
            QueryFamily family,
            SearchPolicy policy,
            String reason
    ) implements CaseScore {
    }
}
