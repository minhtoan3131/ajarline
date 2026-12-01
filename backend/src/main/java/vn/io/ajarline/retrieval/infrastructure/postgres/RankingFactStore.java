package vn.io.ajarline.retrieval.infrastructure.postgres;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Reads facts of the search data that only ranking needs. The caller owns the
 * transaction.
 */
@Repository
public class RankingFactStore {

    private static final String FRESHNESS_QUERY = """
            SELECT content_id, freshness_at
              FROM retrieval_entity
             WHERE content_id = ANY (CAST(:ids AS uuid[]))
               AND freshness_at IS NOT NULL
            """;

    private final JdbcClient jdbc;

    public RankingFactStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Returns the time that tells how new each item is. An item without such a time has
     * no entry.
     */
    public Map<UUID, Instant> findFreshness(Collection<UUID> contentIds) {
        if (contentIds.isEmpty()) {
            return Map.of();
        }
        return jdbc.sql(FRESHNESS_QUERY)
                .param("ids", new SqlArrayValue("uuid", contentIds.toArray()))
                .query((row, rowNumber) -> Map.entry(
                        row.getObject("content_id", UUID.class),
                        row.getObject("freshness_at", OffsetDateTime.class).toInstant()))
                .list()
                .stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }
}
