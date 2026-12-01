package vn.io.ajarline.retrieval.contract;

import vn.io.ajarline.content.contract.ContentType;

import java.util.Set;

/**
 * Runs one search with a policy that the caller chooses. It is the only way for another
 * capability to run a policy that public search does not use.
 */
public interface EvaluationSearch {

    /**
     * Runs the search through the same path as public search and returns the first page
     * of 10 results.
     *
     * @throws EvaluationUnavailableException when no safe answer exists
     */
    EvaluationResult run(String query, Set<ContentType> types, SearchPolicy policy);
}
