package vn.io.ajarline.retrieval.infrastructure.postgres;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Repository;
import vn.io.ajarline.retrieval.model.ExactHit;
import vn.io.ajarline.retrieval.model.FtsHit;
import vn.io.ajarline.retrieval.model.LexicalField;
import vn.io.ajarline.retrieval.query.ExpressionSourceKind;
import vn.io.ajarline.retrieval.query.SearchProbes;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Finds the content items that match the probes of one search. The caller owns the
 * transaction.
 *
 * <p>Both queries read only the given content ids. They do not know which items are
 * public, so the caller must pass public ids.</p>
 */
@Repository
public class LexicalSearchStore {

    // phraseto_tsquery reads its input as plain words, never as query operators.
    // The words are prepared as in the index: unaccent, then 'simple'.
    // search_vector joins four fields, so a phrase can match across two of them.
    // Such a match has no single field and is left out.
    private static final String FTS_QUERY = """
            WITH probe AS (
                SELECT given.ordinal,
                       phraseto_tsquery('simple', unaccent(given.probe_text)) AS query
                  FROM unnest(CAST(:texts AS text[]))
                       WITH ORDINALITY AS given(probe_text, ordinal)
            ),
            matched AS (
                SELECT entity.content_id,
                       probe.ordinal,
                       ts_filter(entity.search_vector, '{a}') @@ probe.query AS in_a,
                       ts_filter(entity.search_vector, '{b}') @@ probe.query AS in_b,
                       ts_filter(entity.search_vector, '{c}') @@ probe.query AS in_c,
                       ts_filter(entity.search_vector, '{d}') @@ probe.query AS in_d,
                       entity.code_vector @@ probe.query AS in_code,
                       ts_rank_cd(entity.search_vector, probe.query) AS text_rank
                  FROM probe
                  JOIN retrieval_entity entity
                    ON entity.search_vector @@ probe.query
                    OR entity.code_vector @@ probe.query
                 WHERE entity.content_id = ANY (CAST(:ids AS uuid[]))
            )
            SELECT content_id, ordinal, in_a, in_b, in_c, in_d, in_code,
                   CASE WHEN in_a OR in_b OR in_c OR in_d THEN text_rank ELSE 0 END
                       AS fts_rank
              FROM matched
             WHERE in_a OR in_b OR in_c OR in_d OR in_code
            """;

    private static final String EXACT_QUERY = """
            SELECT content_id, normalized_expression, case_folded_expression, source_kind
              FROM retrieval_technical_expression
             WHERE case_folded_expression = ANY (CAST(:texts AS text[]))
               AND content_id = ANY (CAST(:ids AS uuid[]))
            """;

    private final JdbcClient jdbc;

    public LexicalSearchStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Returns one hit for each pair of content item and probe that match.
     */
    public List<FtsHit> findFtsHits(
            List<SearchProbes.FtsProbe> probes, Set<UUID> contentIds) {
        if (probes.isEmpty() || contentIds.isEmpty()) {
            return List.of();
        }
        List<String> texts = probes.stream().map(SearchProbes.FtsProbe::text).toList();
        return jdbc.sql(FTS_QUERY)
                .param("texts", arrayOf("text", texts))
                .param("ids", arrayOf("uuid", contentIds))
                .query((row, rowNumber) -> new FtsHit(
                        row.getObject("content_id", UUID.class),
                        // The ordinal starts at 1.
                        probes.get(row.getInt("ordinal") - 1),
                        matchedFields(row),
                        row.getDouble("fts_rank")))
                .list();
    }

    /**
     * Returns one hit for each stored expression and lookup that are equal when case is
     * ignored.
     */
    public List<ExactHit> findExactHits(
            List<SearchProbes.ExactLookup> lookups, Set<UUID> contentIds) {
        if (lookups.isEmpty() || contentIds.isEmpty()) {
            return List.of();
        }
        // Several lookups can differ in letter case only.
        Map<String, List<SearchProbes.ExactLookup>> lookupsByText = lookups.stream()
                .collect(Collectors.groupingBy(lookup -> lookup.expression().caseFolded()));
        List<StoredExpression> found = jdbc.sql(EXACT_QUERY)
                .param("texts", arrayOf("text", lookupsByText.keySet()))
                .param("ids", arrayOf("uuid", contentIds))
                .query((row, rowNumber) -> new StoredExpression(
                        row.getObject("content_id", UUID.class),
                        row.getString("normalized_expression"),
                        row.getString("case_folded_expression"),
                        ExpressionSourceKind.valueOf(row.getString("source_kind"))))
                .list();
        return found.stream()
                .flatMap(stored -> lookupsByText.get(stored.caseFolded()).stream()
                        .map(lookup -> new ExactHit(
                                stored.contentId(),
                                lookup,
                                stored.normalized(),
                                stored.caseFolded(),
                                stored.sourceKind())))
                .toList();
    }

    /**
     * One array is one parameter, so the number of values has no parameter limit.
     */
    private static SqlArrayValue arrayOf(String elementType, Collection<?> values) {
        return new SqlArrayValue(elementType, values.toArray());
    }

    private static Set<LexicalField> matchedFields(ResultSet row) throws SQLException {
        Set<LexicalField> fields = EnumSet.noneOf(LexicalField.class);
        for (LexicalField field : LexicalField.values()) {
            // The columns are in_a, in_b, in_c, in_d and in_code.
            if (row.getBoolean("in_" + field.name().toLowerCase(Locale.ROOT))) {
                fields.add(field);
            }
        }
        return fields;
    }

    private record StoredExpression(
            UUID contentId,
            String normalized,
            String caseFolded,
            ExpressionSourceKind sourceKind
    ) {
    }
}
