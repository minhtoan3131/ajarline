package vn.io.ajarline.retrieval.application;

import vn.io.ajarline.retrieval.model.SearchTrace;

/**
 * The answer of one search.
 *
 * @param degraded true when another policy ran than the requested one
 */
public record SearchOutcome(SearchResultPage page, SearchTrace trace, boolean degraded) {
}
