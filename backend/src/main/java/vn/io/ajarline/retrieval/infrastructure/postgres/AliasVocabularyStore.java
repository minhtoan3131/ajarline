package vn.io.ajarline.retrieval.infrastructure.postgres;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.io.ajarline.retrieval.query.AliasVocabulary;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Reads the vocabulary that search uses. The caller owns the transaction.
 */
@Repository
public class AliasVocabularyStore {

    private final JdbcClient jdbc;

    public AliasVocabularyStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public long readVersion() {
        return jdbc.sql("SELECT version FROM retrieval_vocabulary_state WHERE id = 1")
                .query(Long.class)
                .single();
    }

    /**
     * Returns every active Concept that has at least one expression, in a stable order.
     */
    public List<AliasVocabulary.Concept> findActiveConcepts() {
        List<Row> rows = jdbc.sql("""
                        SELECT concept.id,
                               entry.expression,
                               entry.normalized_expression,
                               entry.auto_expand
                          FROM retrieval_concept concept
                          JOIN retrieval_concept_expression entry
                            ON entry.concept_id = concept.id
                         WHERE concept.active
                         ORDER BY concept.id, entry.normalized_expression
                        """)
                .query((row, rowNumber) -> new Row(
                        row.getObject("id", UUID.class),
                        new AliasVocabulary.Expression(
                                row.getString("expression"),
                                row.getString("normalized_expression"),
                                row.getBoolean("auto_expand"))))
                .list();
        // A linked map keeps the order of the rows.
        return rows.stream()
                .collect(Collectors.groupingBy(
                        Row::conceptId,
                        LinkedHashMap::new,
                        Collectors.mapping(Row::expression, Collectors.toList())))
                .entrySet().stream()
                .map(entry -> new AliasVocabulary.Concept(entry.getKey(), entry.getValue()))
                .toList();
    }

    private record Row(UUID conceptId, AliasVocabulary.Expression expression) {
    }
}
