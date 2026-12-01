package vn.io.ajarline.learning.contract;

import java.util.Objects;

/**
 * Where a public item sits in the learning hierarchy.
 *
 * @param position the rank among the public children of the parent, starting at 1;
 *        null for a Series, which has no parent
 */
public record LearningPosition(Level level, Integer position) {

    public LearningPosition {
        Objects.requireNonNull(level, "level");
        if ((level == Level.SERIES) != (position == null)) {
            throw new IllegalArgumentException("Only a Series has no position.");
        }
        if (position != null && position < 1) {
            throw new IllegalArgumentException("The position starts at 1.");
        }
    }

    public enum Level {
        SERIES,
        MODULE,
        ARTICLE
    }
}
