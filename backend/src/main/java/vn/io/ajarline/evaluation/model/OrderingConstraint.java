package vn.io.ajarline.evaluation.model;

import java.util.UUID;

/**
 * The content "before" must be ranked above the content "after".
 */
public record OrderingConstraint(UUID before, UUID after) {

    public OrderingConstraint {
        if (before == null || after == null) {
            throw new IllegalArgumentException("before and after are required.");
        }
    }
}
