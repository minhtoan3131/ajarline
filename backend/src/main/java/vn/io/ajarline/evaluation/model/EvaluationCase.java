package vn.io.ajarline.evaluation.model;

import vn.io.ajarline.content.contract.ContentType;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * One query with the content that should answer it.
 * A case that expects no result has no judgments. Any other case has at least one.
 *
 * @param types the types that the search may return
 * @param ordering pairs that must keep their order in the results
 * @param holdout true when the case is kept for the final check and is not used to choose values
 */
public record EvaluationCase(
        String id,
        String query,
        Set<ContentType> types,
        QueryFamily family,
        List<Judgment> judgments,
        List<OrderingConstraint> ordering,
        boolean expectNoResult,
        boolean holdout
) {

    public EvaluationCase {
        if (id == null || id.isBlank()) {
            throw new DatasetException(null, "id", "is required");
        }
        if (query == null || query.isBlank()) {
            throw new DatasetException(id, "query", "is required");
        }
        if (types == null || types.isEmpty()) {
            throw new DatasetException(id, "allowedResultTypes", "needs at least one type");
        }
        if (family == null) {
            throw new DatasetException(id, "category", "is required");
        }
        if (judgments == null || ordering == null) {
            throw new IllegalArgumentException("judgments and ordering must not be null.");
        }
        types = Collections.unmodifiableSet(EnumSet.copyOf(types));
        judgments = List.copyOf(judgments);
        ordering = List.copyOf(ordering);

        Set<UUID> judged = judgments.stream()
                .map(Judgment::contentId)
                .collect(Collectors.toSet());
        if (judged.size() != judgments.size()) {
            throw new DatasetException(id, "judgments", "a contentId is listed more than once");
        }
        if (expectNoResult && !(judgments.isEmpty() && ordering.isEmpty())) {
            throw new DatasetException(id, "judgments",
                    "must be empty when expectNoResult is true");
        }
        if (!expectNoResult && judgments.isEmpty()) {
            throw new DatasetException(id, "judgments",
                    "needs at least one judgment unless expectNoResult is true");
        }
        for (OrderingConstraint constraint : ordering) {
            if (constraint.before().equals(constraint.after())) {
                throw new DatasetException(id, "orderingConstraints",
                        "before and after must be different");
            }
            if (!judged.contains(constraint.before()) || !judged.contains(constraint.after())) {
                throw new DatasetException(id, "orderingConstraints",
                        "must use contentIds that are in judgments");
            }
        }
    }

    public Map<UUID, Relevance> relevanceById() {
        return judgments.stream()
                .collect(Collectors.toMap(Judgment::contentId, Judgment::relevance));
    }
}
