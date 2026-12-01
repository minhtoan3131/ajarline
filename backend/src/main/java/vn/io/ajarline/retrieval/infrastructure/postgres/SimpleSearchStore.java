package vn.io.ajarline.retrieval.infrastructure.postgres;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Finds the content items whose text holds every given word. The caller owns the
 * transaction and passes only public ids.
 */
@Repository
public class SimpleSearchStore {

    // The text is the title, the summary and the own text of the item. Text and words
    // are both in NFC and in lower case. A word may be a part of a longer word.
    private static final String QUERY = """
            SELECT content_id
              FROM retrieval_entity
             WHERE content_id = ANY (CAST(:ids AS uuid[]))
               AND NOT EXISTS (
                   SELECT 1
                     FROM unnest(CAST(:tokens AS text[])) AS probe(token)
                    WHERE strpos(
                              lower(normalize(
                                  title_snapshot || ' ' || summary_snapshot
                                      || ' ' || lexical_text_d,
                                  NFC)),
                              probe.token) = 0)
             ORDER BY content_id
            """;

    private final JdbcClient jdbc;

    public SimpleSearchStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Returns the ids, among the given ones, whose text holds every word. The words must
     * be in NFC and in lower case.
     */
    public List<UUID> findMatches(List<String> words, Set<UUID> contentIds) {
        if (words.isEmpty() || contentIds.isEmpty()) {
            return List.of();
        }
        return jdbc.sql(QUERY)
                .param("ids", new SqlArrayValue("uuid", contentIds.toArray()))
                .param("tokens", new SqlArrayValue("text", words.toArray()))
                .query((row, rowNumber) -> row.getObject("content_id", UUID.class))
                .list();
    }
}
