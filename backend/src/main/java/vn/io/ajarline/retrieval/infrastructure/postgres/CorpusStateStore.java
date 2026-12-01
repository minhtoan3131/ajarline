package vn.io.ajarline.retrieval.infrastructure.postgres;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Repository;

import java.util.Set;
import java.util.UUID;

/**
 * Counts the search data of content items. The caller owns the transaction.
 */
@Repository
public class CorpusStateStore {

    private final JdbcClient jdbc;

    public CorpusStateStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public EntityCounts countEntities(Set<UUID> contentIds) {
        if (contentIds.isEmpty()) {
            return new EntityCounts(0, 0);
        }
        return jdbc.sql("""
                        SELECT count(*) AS entities,
                               count(*) FILTER (WHERE semantic_state = 'READY')
                                   AS semantic_ready
                          FROM retrieval_entity
                         WHERE content_id = ANY (CAST(:ids AS uuid[]))
                        """)
                .param("ids", new SqlArrayValue("uuid", contentIds.toArray()))
                .query((row, rowNumber) -> new EntityCounts(
                        row.getInt("entities"), row.getInt("semantic_ready")))
                .single();
    }

    public record EntityCounts(int entities, int semanticReady) {
    }
}
