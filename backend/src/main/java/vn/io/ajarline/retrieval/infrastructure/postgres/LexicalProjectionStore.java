package vn.io.ajarline.retrieval.infrastructure.postgres;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.io.ajarline.retrieval.projection.EntityExpression;
import vn.io.ajarline.retrieval.projection.LexicalDocument;

import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/**
 * Writes the lexical search data of content items. The caller owns the transaction.
 */
@Repository
public class LexicalProjectionStore {

    private final JdbcClient jdbc;
    // JdbcClient has no batch operation.
    private final NamedParameterJdbcTemplate batchJdbc;

    public LexicalProjectionStore(JdbcClient jdbc, NamedParameterJdbcTemplate batchJdbc) {
        this.jdbc = jdbc;
        this.batchJdbc = batchJdbc;
    }

    /**
     * Adds the search data of an item, or replaces all of it. The semantic data becomes
     * pending again, because it belongs to the old revision.
     */
    public void upsertEntity(UUID contentId, long sourceRevision, int projectionVersion,
                             LexicalDocument document, Instant now) {
        // A search must prepare its words in the same way: unaccent, then 'simple'.
        jdbc.sql("""
                        INSERT INTO retrieval_entity
                            (content_id, result_type, source_revision, projection_version,
                             title_snapshot, summary_snapshot,
                             lexical_text_a, lexical_text_b, lexical_text_c, lexical_text_d,
                             lexical_text_code,
                             search_vector,
                             code_vector,
                             freshness_at, semantic_state, semantic_ready_at,
                             activated_at, updated_at)
                        VALUES
                            (:contentId, :resultType, :sourceRevision, :projectionVersion,
                             :titleSnapshot, :summarySnapshot,
                             :textA, :textB, :textC, :textD,
                             :textCode,
                             setweight(to_tsvector('simple', unaccent(:textA)), 'A')
                                 || setweight(to_tsvector('simple', unaccent(:textB)), 'B')
                                 || setweight(to_tsvector('simple', unaccent(:textC)), 'C')
                                 || setweight(to_tsvector('simple', unaccent(:textD)), 'D'),
                             to_tsvector('simple', unaccent(:textCode)),
                             :freshnessAt, 'PENDING', NULL,
                             :now, :now)
                        ON CONFLICT (content_id) DO UPDATE SET
                            result_type = EXCLUDED.result_type,
                            source_revision = EXCLUDED.source_revision,
                            projection_version = EXCLUDED.projection_version,
                            title_snapshot = EXCLUDED.title_snapshot,
                            summary_snapshot = EXCLUDED.summary_snapshot,
                            lexical_text_a = EXCLUDED.lexical_text_a,
                            lexical_text_b = EXCLUDED.lexical_text_b,
                            lexical_text_c = EXCLUDED.lexical_text_c,
                            lexical_text_d = EXCLUDED.lexical_text_d,
                            lexical_text_code = EXCLUDED.lexical_text_code,
                            search_vector = EXCLUDED.search_vector,
                            code_vector = EXCLUDED.code_vector,
                            freshness_at = EXCLUDED.freshness_at,
                            semantic_state = EXCLUDED.semantic_state,
                            semantic_ready_at = EXCLUDED.semantic_ready_at,
                            activated_at = EXCLUDED.activated_at,
                            updated_at = EXCLUDED.updated_at
                        """)
                .param("contentId", contentId)
                .param("resultType", document.resultType().name())
                .param("sourceRevision", sourceRevision)
                .param("projectionVersion", projectionVersion)
                .param("titleSnapshot", document.titleSnapshot())
                .param("summarySnapshot", document.summarySnapshot())
                .param("textA", document.textA())
                .param("textB", document.textB())
                .param("textC", document.textC())
                .param("textD", document.textD())
                .param("textCode", document.textCode())
                // The type is given because the value can be null.
                .param("freshnessAt", toOffsetTime(document.freshnessAt()),
                        Types.TIMESTAMP_WITH_TIMEZONE)
                .param("now", toOffsetTime(now))
                .update();
    }

    /**
     * Removes all expressions of the item, then adds the given ones. The list must have
     * no repeated pair of expression text and source kind.
     */
    public void replaceExpressions(UUID contentId, long sourceRevision,
                                   List<EntityExpression> expressions) {
        jdbc.sql("DELETE FROM retrieval_technical_expression WHERE content_id = :contentId")
                .param("contentId", contentId)
                .update();

        SqlParameterSource[] rows = expressions.stream()
                .map(entry -> new MapSqlParameterSource()
                        .addValue("id", UUID.randomUUID())
                        .addValue("contentId", contentId)
                        .addValue("sourceRevision", sourceRevision)
                        .addValue("expression", entry.expression().surface())
                        .addValue("normalized", entry.expression().normalized())
                        .addValue("caseFolded", entry.expression().caseFolded())
                        .addValue("sourceKind", entry.sourceKind().name())
                        .addValue("ordinal", entry.ordinal()))
                .toArray(SqlParameterSource[]::new);
        batchJdbc.batchUpdate("""
                INSERT INTO retrieval_technical_expression
                    (id, content_id, source_revision, expression, normalized_expression,
                     case_folded_expression, source_kind, ordinal)
                VALUES
                    (:id, :contentId, :sourceRevision, :expression, :normalized,
                     :caseFolded, :sourceKind, :ordinal)
                """, rows);
    }

    private static OffsetDateTime toOffsetTime(Instant time) {
        return time == null ? null : time.atOffset(ZoneOffset.UTC);
    }
}
