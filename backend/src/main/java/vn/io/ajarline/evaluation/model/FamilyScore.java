package vn.io.ajarline.evaluation.model;

import vn.io.ajarline.retrieval.contract.SearchPolicy;

public record FamilyScore(QueryFamily family, SearchPolicy policy, ScoreSummary summary) {
}
