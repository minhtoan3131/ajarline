package vn.io.ajarline.evaluation.model;

/**
 * The numbers of a group of case runs. A null number means that no case in the group applies.
 *
 * @param cases all runs in the group, including excluded ones
 * @param excluded runs that are not scored because the search was degraded
 * @param unjudged results in the first 10 that no judgment covers. A high number means that
 *                 judgments are missing. It does not say that a policy is good or bad.
 * @param nonEmptyRate the share of no-result cases that still got results
 */
public record ScoreSummary(
        int cases,
        int excluded,
        Double ndcg,
        Double recall,
        Double mrr,
        int unjudged,
        int orderingViolations,
        Double nonEmptyRate
) {
}
