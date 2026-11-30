package vn.io.ajarline.retrieval.infrastructure.postgres;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Repository;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.SemanticEvidence;
import vn.io.ajarline.retrieval.semantic.Embedding;
import vn.io.ajarline.retrieval.semantic.EmbeddingModel;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Finds the content items that are nearest to a query in meaning. The caller owns the
 * transaction.
 *
 * <p>The query reads only the given content ids. It does not know which items are
 * public, so the caller must pass public ids.</p>
 */
@Repository
public class SemanticSearchStore {

    // <=> is the cosine distance. There is no vector index.
    // "best" keeps one passage for each item, so the limit counts items.
    // No similarity threshold here: the Gate decides.
    private static final String BEST_PASSAGE_QUERY = """
            WITH scored AS (
                SELECT passage.content_id, passage.ordinal, passage.source_revision,
                       1 - (passage.embedding <=> CAST(:query AS vector(384))) AS similarity
                  FROM retrieval_passage passage
                  JOIN retrieval_entity entity ON entity.content_id = passage.content_id
                 WHERE passage.content_id = ANY (CAST(:ids AS uuid[]))
                   AND entity.semantic_state = 'READY'
                   AND passage.source_revision = entity.source_revision
                   AND passage.embedding_model = :model
                   AND passage.embedding_revision = :revision
            ),
            best AS (
                SELECT DISTINCT ON (content_id)
                       content_id, ordinal, source_revision, similarity
                  FROM scored
                 ORDER BY content_id, similarity DESC, ordinal
            )
            SELECT content_id, ordinal, source_revision, similarity
              FROM best
             ORDER BY similarity DESC, content_id
             LIMIT :limit
            """;

    private final JdbcClient jdbc;

    public SemanticSearchStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Returns one candidate for each content item that has a usable passage, the most
     * similar first.
     *
     * @param model only passages of this model and revision are compared
     * @param limit the largest number of content items
     */
    public List<RetrievalCandidate> findBest(
            Embedding query, EmbeddingModel model, Set<UUID> contentIds, int limit) {
        if (contentIds.isEmpty()) {
            return List.of();
        }
        return jdbc.sql(BEST_PASSAGE_QUERY)
                .param("query", PgVector.literalOf(query))
                .param("ids", new SqlArrayValue("uuid", contentIds.toArray()))
                .param("model", model.modelId())
                .param("revision", model.revision())
                .param("limit", limit)
                .query((row, rowNumber) -> RetrievalCandidate.semantic(
                        row.getObject("content_id", UUID.class),
                        new SemanticEvidence(
                                row.getInt("ordinal"),
                                row.getLong("source_revision"),
                                row.getDouble("similarity"))))
                .list();
    }
}
