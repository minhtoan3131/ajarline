package vn.io.ajarline.support;

import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.retrieval.infrastructure.postgres.ClaimedProjectionJob;

import java.util.UUID;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;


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

    public record StoredJob(
            String state,
            int attemptCount,
            Instant availableAt,
            Instant startedAt,
            Instant finishedAt,
            String errorCode,
            String errorMessage
    ) {
    }

    /**
     * Inserts a job for revision 1 that no worker has taken. The content item must exist.
     */
    public static UUID insertPendingJob(
            JdbcTemplate jdbcTemplate, UUID contentId, Instant availableAt) {
        UUID id = UUID.randomUUID();
        OffsetDateTime time = availableAt.atOffset(ZoneOffset.UTC);
        jdbcTemplate.update("""
                INSERT INTO retrieval_projection_job
                    (id, content_id, target_revision, state, attempt_count,
                     available_at, created_at)
                VALUES (?, ?, 1, 'PENDING', 0, ?, ?)
                """, id, contentId, time, time);
        return id;
    }

    /**
     * Inserts a running job for revision 1. The content item must exist.
     */
    public static ClaimedProjectionJob insertRunningJob(
            JdbcTemplate jdbcTemplate, UUID contentId, int attemptCount, Instant startedAt) {
        UUID id = UUID.randomUUID();
        OffsetDateTime time = startedAt.atOffset(ZoneOffset.UTC);
        jdbcTemplate.update("""
                INSERT INTO retrieval_projection_job
                    (id, content_id, target_revision, state, attempt_count,
                     available_at, created_at, started_at)
                VALUES (?, ?, 1, 'RUNNING', ?, ?, ?, ?)
                """, id, contentId, attemptCount, time, time, time);
        return new ClaimedProjectionJob(id, contentId, 1, attemptCount);
    }

    public static StoredJob readJob(JdbcTemplate jdbcTemplate, UUID id) {
        return jdbcTemplate.queryForObject("""
                SELECT state, attempt_count, available_at, started_at, finished_at,
                       last_error_code, last_error_message
                  FROM retrieval_projection_job
                 WHERE id = ?
                """, (row, rowNumber) -> new StoredJob(
                row.getString("state"),
                row.getInt("attempt_count"),
                instantOf(row.getObject("available_at", OffsetDateTime.class)),
                instantOf(row.getObject("started_at", OffsetDateTime.class)),
                instantOf(row.getObject("finished_at", OffsetDateTime.class)),
                row.getString("last_error_code"),
                row.getString("last_error_message")), id);
    }

    /**
     * Inserts search data without any search words. The content item must exist.
     */
    public static void insertSearchData(JdbcTemplate jdbcTemplate, UUID contentId,
                                        long sourceRevision, String semanticState) {
        jdbcTemplate.update("""
                INSERT INTO retrieval_entity
                    (content_id, result_type, source_revision, projection_version,
                     title_snapshot, summary_snapshot,
                     lexical_text_a, lexical_text_b, lexical_text_c, lexical_text_d,
                     lexical_text_code, search_vector, code_vector,
                     semantic_state, activated_at, updated_at)
                SELECT id, type, ?, 3,
                       title, coalesce(summary, ''),
                       title, '', '', '',
                       '', ''::tsvector, ''::tsvector,
                       ?, now(), now()
                  FROM content_item
                 WHERE id = ?
                """, sourceRevision, semanticState, contentId);
    }

    public static String readSemanticState(JdbcTemplate jdbcTemplate, UUID contentId) {
        return jdbcTemplate.queryForObject(
                "SELECT semantic_state FROM retrieval_entity WHERE content_id = ?",
                String.class, contentId);
    }

    private static Instant instantOf(OffsetDateTime time) {
        return time == null ? null : time.toInstant();
    }

}
