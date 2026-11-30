package vn.io.ajarline.retrieval.infrastructure.postgres;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.PublicationStatus;
import vn.io.ajarline.retrieval.projection.LexicalDocument;
import vn.io.ajarline.retrieval.projection.Passage;
import vn.io.ajarline.support.ContentTestData;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.TopicTestData;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static vn.io.ajarline.support.PassageTestData.MODEL;
import static vn.io.ajarline.support.PassageTestData.passage;
import static vn.io.ajarline.support.PassageTestData.unitEmbedding;

@SpringBootTest
@Import(PostgreSqlTestConfiguration.class)
class SemanticProjectionStoreIT {

    private static final Instant NOW = Instant.parse("2026-11-30T00:00:00Z");
    private static final UUID ARTICLE_ID = TopicTestData.uuid(5101);

    @Autowired private SemanticProjectionStore store;
    @Autowired private LexicalProjectionStore lexicalStore;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void insertArticleWithSearchData() {
        deleteRows();
        ContentTestData.insertArticle(
                jdbc, ARTICLE_ID, "an-article", "A title", PublicationStatus.DRAFT);
        lexicalStore.upsertEntity(ARTICLE_ID, 1, 3,
                new LexicalDocument(ContentType.ARTICLE, "A title", "", "A title",
                        "", "", "", "", null, List.of()),
                NOW);
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    void replacePassages_ShouldSaveEveryValue_WhenPassagesAreNew() {
        Passage opening = passage(0, "Opening text");
        Passage section = new Passage(1, List.of("Giao dịch", "Rollback"), "Section text", 7);

        store.replacePassages(ARTICLE_ID, 1, MODEL, List.of(opening, section),
                List.of(unitEmbedding(0), unitEmbedding(1)), NOW);

        assertThat(jdbc.queryForList("""
                SELECT concat_ws(';', ordinal, source_revision,
                                 array_to_string(heading_path, '>'), passage_text,
                                 token_count, embedding_model, embedding_revision)
                  FROM retrieval_passage
                 ORDER BY ordinal
                """, String.class)).containsExactly(
                "0;1;;Opening text;3;test-model;test-revision",
                "1;1;Giao dịch>Rollback;Section text;7;test-model;test-revision");
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM retrieval_passage WHERE created_at = ?
                """, Long.class, NOW.atOffset(ZoneOffset.UTC))).isEqualTo(2);
    }

    @Test
    void replacePassages_ShouldSaveVector_WhenReadBackWithCosineDistance() {
        store.replacePassages(ARTICLE_ID, 1, MODEL, List.of(passage(0, "Text")),
                List.of(unitEmbedding(5)), NOW);

        assertThat(distanceTo(5)).isCloseTo(0, within(1e-6));
        assertThat(distanceTo(6)).isCloseTo(1, within(1e-6));
    }

    @Test
    void replacePassages_ShouldRemoveOldPassages_WhenCalledAgain() {
        store.replacePassages(ARTICLE_ID, 1, MODEL,
                List.of(passage(0, "Old one"), passage(1, "Old two")),
                List.of(unitEmbedding(0), unitEmbedding(1)), NOW);

        store.replacePassages(ARTICLE_ID, 1, MODEL, List.of(passage(0, "New one")),
                List.of(unitEmbedding(0)), NOW);

        assertThat(passageTexts()).containsExactly("New one");
    }

    @Test
    void replacePassages_ShouldChangeNothing_WhenListSizesDiffer() {
        store.replacePassages(ARTICLE_ID, 1, MODEL, List.of(passage(0, "Old")),
                List.of(unitEmbedding(0)), NOW);

        assertThatThrownBy(() -> store.replacePassages(ARTICLE_ID, 1, MODEL,
                List.of(passage(0, "New")), List.of(), NOW))
                // Spring translates the error of a @Repository bean into a data access error.
                .isInstanceOf(InvalidDataAccessApiUsageException.class);

        assertThat(passageTexts()).containsExactly("Old");
    }

    @Test
    void replacePassages_ShouldFail_WhenOrdinalRepeats() {
        assertThatThrownBy(() -> store.replacePassages(ARTICLE_ID, 1, MODEL,
                List.of(passage(0, "One"), passage(0, "Two")),
                List.of(unitEmbedding(0), unitEmbedding(1)), NOW))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void insert_ShouldFail_WhenVectorHasWrongSize() {
        assertThatThrownBy(() -> insertRawPassage("[1,0,0]"))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("384");
    }

    @Test
    void insert_ShouldFail_WhenVectorIsMissing() {
        assertThatThrownBy(() -> insertRawPassage(null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void delete_ShouldRemovePassages_WhenSearchDataIsDeleted() {
        store.replacePassages(ARTICLE_ID, 1, MODEL, List.of(passage(0, "Text")),
                List.of(unitEmbedding(0)), NOW);

        jdbc.update("DELETE FROM retrieval_entity WHERE content_id = ?", ARTICLE_ID);

        assertThat(passageTexts()).isEmpty();
    }

    @Test
    void sourceRevisionOf_ShouldReturnEmpty_WhenItemHasNoSearchData() {
        assertThat(store.sourceRevisionOf(ARTICLE_ID)).hasValue(1);
        assertThat(store.sourceRevisionOf(TopicTestData.uuid(5199))).isEmpty();
    }

    @Test
    void markReady_ShouldSetStateAndTime_WhenItemHasSearchData() {
        store.markReady(ARTICLE_ID, NOW);

        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM retrieval_entity
                 WHERE content_id = ? AND semantic_state = 'READY' AND semantic_ready_at = ?
                """, Long.class, ARTICLE_ID, NOW.atOffset(ZoneOffset.UTC))).isEqualTo(1);
    }

    private double distanceTo(int position) {
        float[] values = unitEmbedding(position).values();
        StringBuilder literal = new StringBuilder("[");
        for (float value : values) {
            literal.append(value).append(',');
        }
        literal.setCharAt(literal.length() - 1, ']');
        return jdbc.queryForObject(
                "SELECT embedding <=> ?::vector FROM retrieval_passage",
                Double.class, literal.toString());
    }

    private void insertRawPassage(String vector) {
        jdbc.update("""
                INSERT INTO retrieval_passage
                    (id, content_id, source_revision, ordinal, heading_path, passage_text,
                     token_count, embedding, embedding_model, embedding_revision, created_at)
                VALUES (gen_random_uuid(), ?, 1, 0, '{}', 'Text', 1, ?::vector,
                        'test-model', 'test-revision', now())
                """, ARTICLE_ID, vector);
    }

    private List<String> passageTexts() {
        return jdbc.queryForList(
                "SELECT passage_text FROM retrieval_passage ORDER BY ordinal", String.class);
    }
}
