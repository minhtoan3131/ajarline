package vn.io.ajarline.evaluation.model;

import vn.io.ajarline.retrieval.contract.SearchPolicy;

public record OverallScore(SearchPolicy policy, ScoreSummary summary) {
}
