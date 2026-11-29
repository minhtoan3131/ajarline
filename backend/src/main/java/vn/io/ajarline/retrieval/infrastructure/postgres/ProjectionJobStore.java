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
}
