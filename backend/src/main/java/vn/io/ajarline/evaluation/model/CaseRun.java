package vn.io.ajarline.evaluation.model;

import vn.io.ajarline.retrieval.contract.EvaluationResult;
import vn.io.ajarline.retrieval.contract.SearchPolicy;

import java.time.Duration;

/**
 * One case run with one policy. The latency is measured by the runner.
 */
public record CaseRun(
        EvaluationCase evaluationCase,
        SearchPolicy policy,
        EvaluationResult result,
        Duration latency
) {

    public CaseRun {
        if (evaluationCase == null || policy == null || result == null || latency == null) {
            throw new IllegalArgumentException("All fields are required.");
        }
    }
}
