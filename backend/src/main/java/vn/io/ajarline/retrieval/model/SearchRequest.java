package vn.io.ajarline.retrieval.model;

import vn.io.ajarline.content.contract.ContentType;

import java.util.Set;

/**
 * One search to run.
 *
 * @param requestId names this run in logs and in the trace
 * @param types the types to search, not empty
 * @param page zero-based page number
 */
public record SearchRequest(
        String requestId,
        String query,
        Set<ContentType> types,
        int page,
        int size
) {

    public SearchRequest {
        // The message must not hold the query, because it can reach the logs.
        if (requestId == null || requestId.isBlank()
                || query == null || query.isBlank()
                || types.isEmpty() || page < 0 || size < 1) {
            throw new IllegalArgumentException(
                    "requestId and query must not be blank, types must not be empty, "
                            + "page must be at least 0 and size at least 1.");
        }
        types = Set.copyOf(types);
    }
}
