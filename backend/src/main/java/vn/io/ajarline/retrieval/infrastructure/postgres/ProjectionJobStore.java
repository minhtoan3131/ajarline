package vn.io.ajarline.retrieval.infrastructure.postgres;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Repository;
import vn.io.ajarline.content.contract.ProjectionTarget;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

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
     * Counts the jobs of the given targets by state. A job of another revision is not counted.
     * A state without a job has no key.
     */
    public Map<String, Long> countByState(Collection<ProjectionTarget> targets) {
        Object[] contentIds = targets.stream().map(ProjectionTarget::contentId).toArray();
        Object[] revisions = targets.stream().map(ProjectionTarget::revision).toArray();
        return jdbc.sql("""
                        SELECT job.state, count(*) AS total
                          FROM retrieval_projection_job job
                          JOIN unnest(CAST(:contentIds AS uuid[]), CAST(:revisions AS int8[]))
                               AS target(content_id, revision)
                            ON job.content_id = target.content_id
                           AND job.target_revision = target.revision
                         GROUP BY job.state
                        """)
                .param("contentIds", new SqlArrayValue("uuid", contentIds))
                .param("revisions", new SqlArrayValue("int8", revisions))
                .query((row, rowNumber) -> Map.entry(row.getString("state"), row.getLong("total")))
                .list()
                .stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /**
     * Records that a running job made the lexical data active. The job stays running.
     *
     * @return false when no running job has this id
     */
    public boolean markLexicalActivated(UUID jobId, Instant now) {
        return jdbc.sql("""
                        UPDATE retrieval_projection_job
                           SET lexical_activated_at = :now
                         WHERE id = :id AND state = 'RUNNING'
                        """)
                .param("id", jobId)
                .param("now", now.atOffset(ZoneOffset.UTC))
                .update() == 1;
    }

    /**
     * Ends a running job as partial, only when it made the lexical data active. It is
     * not tried again.
     *
     * @param errorMessage at most 500 characters
     * @return false when no running job with active lexical data has this id
     */
    public boolean partial(UUID jobId, String errorCode, String errorMessage, Instant now) {
        return jdbc.sql("""
                        UPDATE retrieval_projection_job
                           SET state = 'PARTIAL',
                               last_error_code = :errorCode,
                               last_error_message = :errorMessage,
                               finished_at = :now
                         WHERE id = :id
                           AND state = 'RUNNING'
                           AND lexical_activated_at IS NOT NULL
                        """)
                .param("id", jobId)
                .param("errorCode", errorCode)
                .param("errorMessage", errorMessage)
                .param("now", now.atOffset(ZoneOffset.UTC))
                .update() == 1;
    }

    /**
     * Marks a running job as completed, with the semantic data active from {@code now}.
     *
     * @return false when no running job has this id
     */
    public boolean completeSemantic(UUID jobId, Instant now) {
        return jdbc.sql("""
                        UPDATE retrieval_projection_job
                           SET state = 'COMPLETED',
                               semantic_completed_at = :now,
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

    /**
     * Takes the oldest pending job that is due, and marks it as running. A job that
     * another transaction is taking is skipped, so two callers never get the same job.
     */
    public Optional<ClaimedProjectionJob> claim(Instant now) {
        // "=" runs the inner query once. With "IN", PostgreSQL may run it again and
        // lock more than one row.
        return jdbc.sql("""
                        UPDATE retrieval_projection_job
                           SET state = 'RUNNING',
                               attempt_count = attempt_count + 1,
                               started_at = :now
                         WHERE id = (SELECT id
                                       FROM retrieval_projection_job
                                      WHERE state = 'PENDING' AND available_at <= :now
                                      ORDER BY available_at, created_at, id
                                      LIMIT 1
                                        FOR UPDATE SKIP LOCKED)
                        RETURNING id, content_id, target_revision, attempt_count
                        """)
                .param("now", now.atOffset(ZoneOffset.UTC))
                .query(ProjectionJobStore::claimedJobOf)
                .optional();
    }

    /**
     * Puts a running job back in the queue. It is due again at {@code availableAt}.
     *
     * @param errorMessage at most 500 characters
     * @return false when no running job has this id
     */
    public boolean retry(UUID jobId, Instant availableAt,
                         String errorCode, String errorMessage) {
        return jdbc.sql("""
                        UPDATE retrieval_projection_job
                           SET state = 'PENDING',
                               available_at = :availableAt,
                               started_at = NULL,
                               last_error_code = :errorCode,
                               last_error_message = :errorMessage
                         WHERE id = :id AND state = 'RUNNING'
                        """)
                .param("id", jobId)
                .param("availableAt", availableAt.atOffset(ZoneOffset.UTC))
                .param("errorCode", errorCode)
                .param("errorMessage", errorMessage)
                .update() == 1;
    }

    /**
     * Ends as partial the running jobs that started before {@code startedBefore}, have
     * no attempt left and made the lexical data active.
     *
     * @return the jobs that ended
     */
    public List<ClaimedProjectionJob> partialTimedOut(
            Instant startedBefore, int maxAttempts,
            String errorCode, String errorMessage, Instant now) {
        return jdbc.sql("""
                        UPDATE retrieval_projection_job
                           SET state = 'PARTIAL',
                               last_error_code = :errorCode,
                               last_error_message = :errorMessage,
                               finished_at = :now
                         WHERE state = 'RUNNING'
                           AND started_at < :startedBefore
                           AND attempt_count >= :maxAttempts
                           AND lexical_activated_at IS NOT NULL
                        RETURNING id, content_id, target_revision, attempt_count
                        """)
                .param("startedBefore", startedBefore.atOffset(ZoneOffset.UTC))
                .param("maxAttempts", maxAttempts)
                .param("errorCode", errorCode)
                .param("errorMessage", errorMessage)
                .param("now", now.atOffset(ZoneOffset.UTC))
                .query(ProjectionJobStore::claimedJobOf)
                .list();
    }

    /**
     * Fails the running jobs that started before {@code startedBefore}, have no attempt
     * left and never made the lexical data active.
     *
     * @return the ids of the failed jobs
     */
    public List<UUID> failTimedOut(Instant startedBefore, int maxAttempts,
                                   String errorCode, String errorMessage, Instant now) {
        return jdbc.sql("""
                        UPDATE retrieval_projection_job
                           SET state = 'FAILED',
                               last_error_code = :errorCode,
                               last_error_message = :errorMessage,
                               finished_at = :now
                         WHERE state = 'RUNNING'
                           AND started_at < :startedBefore
                           AND attempt_count >= :maxAttempts
                           AND lexical_activated_at IS NULL
                        RETURNING id
                        """)
                .param("startedBefore", startedBefore.atOffset(ZoneOffset.UTC))
                .param("maxAttempts", maxAttempts)
                .param("errorCode", errorCode)
                .param("errorMessage", errorMessage)
                .param("now", now.atOffset(ZoneOffset.UTC))
                .query((row, rowNumber) -> row.getObject("id", UUID.class))
                .list();
    }

    /**
     * Puts back in the queue the running jobs that started before {@code startedBefore}
     * and still have an attempt left. They are due at {@code now}.
     *
     * @return how many jobs went back
     */
    public int retryTimedOut(Instant startedBefore, int maxAttempts,
                             String errorCode, String errorMessage, Instant now) {
        return jdbc.sql("""
                        UPDATE retrieval_projection_job
                           SET state = 'PENDING',
                               available_at = :now,
                               started_at = NULL,
                               last_error_code = :errorCode,
                               last_error_message = :errorMessage
                         WHERE state = 'RUNNING'
                           AND started_at < :startedBefore
                           AND attempt_count < :maxAttempts
                        """)
                .param("startedBefore", startedBefore.atOffset(ZoneOffset.UTC))
                .param("maxAttempts", maxAttempts)
                .param("errorCode", errorCode)
                .param("errorMessage", errorMessage)
                .param("now", now.atOffset(ZoneOffset.UTC))
                .update();
    }

    private static ClaimedProjectionJob claimedJobOf(ResultSet row, int rowNumber)
            throws SQLException {
        return new ClaimedProjectionJob(
                row.getObject("id", UUID.class),
                row.getObject("content_id", UUID.class),
                row.getLong("target_revision"),
                row.getInt("attempt_count"));
    }

}
