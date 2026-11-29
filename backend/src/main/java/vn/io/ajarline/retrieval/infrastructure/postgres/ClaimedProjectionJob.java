package vn.io.ajarline.retrieval.infrastructure.postgres;

import java.util.UUID;

/**
 * A job that a worker took. Its state is RUNNING.
 *
 * @param attemptCount how many times a worker took this job, this time included
 */
public record ClaimedProjectionJob(
        UUID id,
        UUID contentId,
        long targetRevision,
        int attemptCount
) {
}