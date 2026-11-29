package vn.io.ajarline.retrieval.infrastructure.postgres;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.io.ajarline.content.contract.ProjectionTarget;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * Reads and writes projection jobs. The caller owns the transaction.
 */
@Repository
public class ProjectionJobStore {

    private final JdbcClient jdbc;

    public ProjectionJobStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Adds a pending job that a worker may take from {@code now} on.
     */
    public void insertPending(ProjectionTarget target, Instant now) {
        // The PostgreSQL driver accepts OffsetDateTime, but not Instant.
        OffsetDateTime time = now.atOffset(ZoneOffset.UTC);
        jdbc.sql("""
                        INSERT INTO retrieval_projection_job
                            (id, content_id, target_revision, state, attempt_count,
                             available_at, created_at)
                        VALUES
                            (:id, :contentId, :targetRevision, 'PENDING', 0, :now, :now)
                        """)
                .param("id", UUID.randomUUID())
                .param("contentId", target.contentId())
                .param("targetRevision", target.revision())
                .param("now", time)
                .update();
    }

    /**
     * Marks a running job as completed, with the lexical data active from {@code now}.
     *
     * @return false when no running job has this id
     */
    public boolean complete(UUID jobId, Instant now) {
        return jdbc.sql("""
                        UPDATE retrieval_projection_job
                           SET state = 'COMPLETED',
                               lexical_activated_at = :now,
                               finished_at = :now
                         WHERE id = :id AND state = 'RUNNING'
                        """)
                .param("id", jobId)
                .param("now", now.atOffset(ZoneOffset.UTC))
                .update() == 1;
    }

    /**
     * Ends a running job whose revision is old. A newer job handles the content.
     *
     * @return false when no running job has this id
     */
    public boolean cancelStale(UUID jobId, Instant now) {
        return jdbc.sql("""
                        UPDATE retrieval_projection_job
                           SET state = 'CANCELLED_STALE',
                               finished_at = :now
                         WHERE id = :id AND state = 'RUNNING'
                        """)
                .param("id", jobId)
                .param("now", now.atOffset(ZoneOffset.UTC))
                .update() == 1;
    }

    /**
     * Ends a running job as failed. It is not tried again.
     *
     * @param errorMessage at most 500 characters
     * @return false when no running job has this id
     */
    public boolean fail(UUID jobId, String errorCode, String errorMessage, Instant now) {
        return jdbc.sql("""
                        UPDATE retrieval_projection_job
                           SET state = 'FAILED',
                               last_error_code = :errorCode,
                               last_error_message = :errorMessage,
                               finished_at = :now
                         WHERE id = :id AND state = 'RUNNING'
                        """)
                .param("id", jobId)
                .param("errorCode", errorCode)
                .param("errorMessage", errorMessage)
                .param("now", now.atOffset(ZoneOffset.UTC))
                .update() == 1;
    }

}
