package vn.io.ajarline.retrieval.application;

import java.util.OptionalLong;

/**
 * How the target revision of a job compares with the revision of its content item.
 */
public enum RevisionCheck {
    /** The job asks for the revision that the content has now. */
    CURRENT,
    /** The content has a newer revision. */
    STALE,
    /** The job asks for a revision that the content never had. This is a data error. */
    AHEAD,
    /** The content item no longer exists. */
    GONE;

    static RevisionCheck of(long targetRevision, OptionalLong currentRevision) {
        if (currentRevision.isEmpty()) {
            return GONE;
        }
        long current = currentRevision.getAsLong();
        if (targetRevision < current) {
            return STALE;
        }
        return targetRevision > current ? AHEAD : CURRENT;
    }
}
