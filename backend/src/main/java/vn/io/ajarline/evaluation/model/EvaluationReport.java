package vn.io.ajarline.evaluation.model;

import vn.io.ajarline.retrieval.contract.ConfigChange;
import vn.io.ajarline.retrieval.contract.SearchPolicy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Everything that one evaluation run writes. It has ids and numbers, never content text.
 * The block runInfo is the only part that differs between two runs of the same input.
 *
 * @param warnings shown first in the report
 * @param repeatCheck whether a second run gave the same ids (A3)
 * @param cases the score of every case and policy, sorted by case id and then by policy
 */
public record EvaluationReport(
        Input input,
        List<String> warnings,
        RepeatCheck repeatCheck,
        List<FamilyScore> byFamily,
        List<OverallScore> overall,
        List<CaseResult> cases,
        List<OrderingViolation> orderingViolations,
        List<DegradedCase> degradedCases,
        RunInfo runInfo
) {

    public EvaluationReport {
        if (input == null || warnings == null || repeatCheck == null || byFamily == null
                || overall == null || cases == null || orderingViolations == null
                || degradedCases == null || runInfo == null) {
            throw new IllegalArgumentException("All parts of the report are required.");
        }
        warnings = List.copyOf(warnings);
        byFamily = List.copyOf(byFamily);
        overall = List.copyOf(overall);
        cases = List.copyOf(cases);
        orderingViolations = List.copyOf(orderingViolations);
        degradedCases = List.copyOf(degradedCases);
    }

    public enum RepeatCheck {
        NOT_RUN,
        SAME,
        DIFFERENT
    }

    /**
     * What one run was made from (A1).
     *
     * @param modelRevision null when no policy used the embedding model
     * @param vocabularyVersion null when the alias vocabulary was not read
     * @param split which cases the run used
     * @param configChanges the config values that differ from the built-in set, sorted by
     *        field; empty when the run used the built-in set
     */
    public record Input(
            int datasetRevision,
            String corpusChecksum,
            int caseCount,
            int publicItems,
            int entities,
            int semanticReady,
            String modelRevision,
            String sourceCommit,
            String configVersion,
            Long vocabularyVersion,
            List<SearchPolicy> policies,
            DatasetSplit split,
            List<ConfigChange> configChanges
    ) {

        public Input {
            if (corpusChecksum == null || sourceCommit == null || configVersion == null
                    || policies == null || split == null || configChanges == null) {
                throw new IllegalArgumentException(
                        "corpusChecksum, sourceCommit, configVersion, policies, split and "
                                + "configChanges are required.");
            }
            policies = List.copyOf(policies);
            configChanges = List.copyOf(configChanges);
        }
    }

    public record OrderingViolation(String caseId, SearchPolicy policy, UUID before, UUID after) {
    }

    public record DegradedCase(String caseId, SearchPolicy policy, String reason) {
    }

    /**
     * The score of one case with one policy. A null number means "not applicable", not zero.
     * An excluded run has no numbers: the search was degraded, so it did not run the policy.
     *
     * @param mrr the mean reciprocal rank of this one case
     * @param unjudged how many of the first 10 results have no judgment; null when excluded
     * @param nonEmptyOnNoResult null unless the case expects no result
     * @param reason why the run is excluded; null when it is scored
     */
    public record CaseResult(
            String caseId,
            QueryFamily family,
            SearchPolicy policy,
            boolean excluded,
            String reason,
            Double ndcg,
            Double recall,
            Double mrr,
            Integer unjudged,
            Boolean nonEmptyOnNoResult
    ) {

        public CaseResult {
            if (caseId == null || family == null || policy == null) {
                throw new IllegalArgumentException("caseId, family and policy are required.");
            }
        }

        /**
         * Copies the numbers that the runner already computed. Nothing is scored again.
         */
        public static CaseResult from(CaseScore score) {
            return switch (score) {
                case CaseScore.Scored scored -> new CaseResult(
                        scored.caseId(), scored.family(), scored.policy(),
                        false, null,
                        rounded(scored.ndcg()),
                        rounded(scored.recall()),
                        rounded(scored.reciprocalRank()),
                        scored.unjudged(),
                        scored.nonEmptyOnNoResult());
                case CaseScore.Excluded excluded -> new CaseResult(
                        excluded.caseId(), excluded.family(), excluded.policy(),
                        true, excluded.reason(),
                        null, null, null, null, null);
            };
        }

        private static Double rounded(Double value) {
            return value == null ? null : EvaluationMetrics.round(value);
        }
    }

    /**
     * The part that changes from run to run: the time, the machine and how long runs took.
     */
    public record RunInfo(Instant runAt, Machine machine, List<LatencySummary> latency) {

        public RunInfo {
            if (runAt == null || machine == null || latency == null) {
                throw new IllegalArgumentException("runAt, machine and latency are required.");
            }
            latency = List.copyOf(latency);
        }
    }

    public record Machine(String os, String architecture, int processors, String javaVersion) {
    }
}
