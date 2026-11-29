package vn.io.ajarline.retrieval.application;

import vn.io.ajarline.retrieval.model.SearchTrace;

public record SearchOutcome(SearchResultPage page, SearchTrace trace) {
}
