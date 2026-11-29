package vn.io.ajarline.support;

import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.retrieval.infrastructure.postgres.ClaimedProjectionJob;

import java.util.UUID;

/**
 * Inserts projection jobs with SQL, so tests can start from any job state.
 */
public final class ProjectionTestData {

    private ProjectionTestData() {
    }

    /**
     * Inserts a job that a worker has taken once. The content item must exist.
     */
    public static ClaimedProjectionJob insertRunningJob(
            JdbcTemplate jdbcTemplate, UUID contentId, long targetRevision) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO retrieval_projection_job
                    (id, content_id, target_revision, state, attempt_count,
                     available_at, created_at, started_at)
                VALUES (?, ?, ?, 'RUNNING', 1, now(), now(), now())
                """, id, contentId, targetRevision);
        return new ClaimedProjectionJob(id, contentId, targetRevision, 1);
    }
}
