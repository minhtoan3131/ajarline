package vn.io.ajarline.retrieval.infrastructure.postgres;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.io.ajarline.retrieval.projection.Passage;
import vn.io.ajarline.retrieval.semantic.Embedding;
import vn.io.ajarline.retrieval.semantic.EmbeddingModel;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.StringJoiner;
import java.util.UUID;
import java.util.stream.IntStream;

/**
 * Writes the semantic search data of content items. The caller owns the transaction.
 */
@Repository
public class SemanticProjectionStore {

    private final JdbcClient jdbc;
    // JdbcClient has no batch operation.
    private final NamedParameterJdbcTemplate batchJdbc;

    public SemanticProjectionStore(JdbcClient jdbc, NamedParameterJdbcTemplate batchJdbc) {
        this.jdbc = jdbc;
        this.batchJdbc = batchJdbc;
    }

    /**
     * Returns the content revision of the saved search data, or empty when the item has
     * no search data.
     */
    public OptionalLong sourceRevisionOf(UUID contentId) {
        Optional<Long> revision = jdbc.sql("""
                        SELECT source_revision
                          FROM retrieval_entity
                         WHERE content_id = :contentId
                        """)
                .param("contentId", contentId)
                .query(Long.class)
                .optional();
        return revision.map(OptionalLong::of).orElse(OptionalLong.empty());
    }

    /**
     * Removes all passages of the item, then adds the given ones. The item must have
     * search data.
     *
     * @param embeddings the vector of each passage, in the same order as the passages
     * @throws org.springframework.dao.InvalidDataAccessApiUsageException when the two lists
     *         have different sizes.
     *         Spring translates the error of a {@code @Repository} bean.
     */
    public void replacePassages(UUID contentId, long sourceRevision, EmbeddingModel model,
                                List<Passage> passages, List<Embedding> embeddings,
                                Instant now) {
        if (passages.size() != embeddings.size()) {
            throw new IllegalArgumentException("Got %d passages but %d embeddings"
                    .formatted(passages.size(), embeddings.size()));
        }
        jdbc.sql("DELETE FROM retrieval_passage WHERE content_id = :contentId")
                .param("contentId", contentId)
                .update();

        OffsetDateTime time = now.atOffset(ZoneOffset.UTC);
        SqlParameterSource[] rows = IntStream.range(0, passages.size())
                .mapToObj(index -> {
                    Passage passage = passages.get(index);
                    return new MapSqlParameterSource()
                            .addValue("id", UUID.randomUUID())
                            .addValue("contentId", contentId)
                            .addValue("sourceRevision", sourceRevision)
                            .addValue("ordinal", passage.ordinal())
                            // The driver saves a String array as a PostgreSQL array.
                            .addValue("headingPath",
                                    passage.headingPath().toArray(String[]::new))
                            .addValue("passageText", passage.text())
                            .addValue("tokenCount", passage.tokenCount())
                            .addValue("embedding", vectorLiteralOf(embeddings.get(index)))
                            .addValue("embeddingModel", model.modelId())
                            .addValue("embeddingRevision", model.revision())
                            .addValue("createdAt", time);
                })
                .toArray(SqlParameterSource[]::new);
        batchJdbc.batchUpdate("""
                INSERT INTO retrieval_passage
                    (id, content_id, source_revision, ordinal, heading_path, passage_text,
                     token_count, embedding, embedding_model, embedding_revision, created_at)
                VALUES
                    (:id, :contentId, :sourceRevision, :ordinal, :headingPath, :passageText,
                     :tokenCount, :embedding::vector(384), :embeddingModel,
                     :embeddingRevision, :createdAt)
                """, rows);
    }

    /**
     * Says that the passages of the item are complete and may be searched.
     */
    public void markReady(UUID contentId, Instant now) {
        jdbc.sql("""
                        UPDATE retrieval_entity
                           SET semantic_state = 'READY',
                               semantic_ready_at = :now,
                               updated_at = :now
                         WHERE content_id = :contentId
                        """)
                .param("contentId", contentId)
                .param("now", now.atOffset(ZoneOffset.UTC))
                .update();
    }

    /**
     * Says that the passages of this revision cannot be built. Nothing changes when the
     * search data has another revision.
     */
    public void markFailed(UUID contentId, long sourceRevision, Instant now) {
        jdbc.sql("""
                        UPDATE retrieval_entity
                           SET semantic_state = 'FAILED',
                               semantic_ready_at = NULL,
                               updated_at = :now
                         WHERE content_id = :contentId
                           AND source_revision = :sourceRevision
                        """)
                .param("contentId", contentId)
                .param("sourceRevision", sourceRevision)
                .param("now", now.atOffset(ZoneOffset.UTC))
                .update();
    }

    // pgvector reads a vector from text such as [0.1,0.2].
    private static String vectorLiteralOf(Embedding embedding) {
        StringJoiner numbers = new StringJoiner(",", "[", "]");
        for (float value : embedding.values()) {
            numbers.add(Float.toString(value));
        }
        return numbers.toString();
    }
}
