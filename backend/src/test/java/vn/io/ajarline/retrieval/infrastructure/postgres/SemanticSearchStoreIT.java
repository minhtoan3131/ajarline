package vn.io.ajarline.retrieval.infrastructure.postgres;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.PublicationStatus;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.projection.LexicalDocument;
import vn.io.ajarline.retrieval.projection.Passage;
import vn.io.ajarline.retrieval.semantic.Embedding;
import vn.io.ajarline.retrieval.semantic.EmbeddingModel;
import vn.io.ajarline.support.ContentTestData;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.TopicTestData;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static vn.io.ajarline.support.PassageTestData.MODEL;
import static vn.io.ajarline.support.PassageTestData.passage;
import static vn.io.ajarline.support.PassageTestData.unitEmbedding;

@SpringBootTest
@Import(PostgreSqlTestConfiguration.class)
class SemanticSearchStoreIT {

    private static final Instant NOW = Instant.parse("2026-11-30T00:00:00Z");
    private static final UUID FIRST = TopicTestData.uuid(5201);
    private static final UUID SECOND = TopicTestData.uuid(5202);
    private static final UUID THIRD = TopicTestData.uuid(5203);
    private static final Set<UUID> ALL_IDS = Set.of(FIRST, SECOND, THIRD);
    private static final Embedding QUERY = unitEmbedding(0);

    @Autowired private SemanticSearchStore store;
    @Autowired private SemanticProjectionStore projections;
    @Autowired private LexicalProjectionStore lexicalStore;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void resetDatabase() {
        deleteRows();
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    void findBest_ShouldUseTheBestPassage_WhenItemHasSeveralPassages() {
        readyItem(FIRST, 0.2, 0.9, 0.5);

        List<RetrievalCandidate> found = findAll();

        assertThat(found).singleElement().satisfies(candidate -> {
            assertThat(candidate.contentId()).isEqualTo(FIRST);
            assertThat(candidate.lexical()).isNull();
            assertThat(candidate.semantic().passageOrdinal()).isEqualTo(1);
            assertThat(candidate.semantic().sourceRevision()).isEqualTo(1);
            assertThat(candidate.semantic().similarity()).isCloseTo(0.9, within(1e-6));
        });
    }

    @Test
    void findBest_ShouldCountContentItems_WhenLimitIsSmall() {
        readyItem(FIRST, 0.9, 0.8, 0.7);
        readyItem(SECOND, 0.6);
        readyItem(THIRD, 0.5);

        List<RetrievalCandidate> found = store.findBest(QUERY, MODEL, ALL_IDS, 2);

        assertThat(found).extracting(RetrievalCandidate::contentId)
                .containsExactly(FIRST, SECOND);
    }

    @Test
    void findBest_ShouldChooseSmallerOrdinal_WhenPassagesTie() {
        readyItem(FIRST, 0.4, 0.8, 0.8);

        assertThat(findAll().getFirst().semantic().passageOrdinal()).isEqualTo(1);
    }

    @Test
    void findBest_ShouldOrderByContentId_WhenItemsTie() {
        readyItem(SECOND, 0.7);
        readyItem(FIRST, 0.7);

        assertThat(findAll()).extracting(RetrievalCandidate::contentId)
                .containsExactly(FIRST, SECOND);
    }

    @Test
    void findBest_ShouldSkipItem_WhenItsIdIsNotGiven() {
        readyItem(FIRST, 0.9);
        readyItem(SECOND, 0.5);

        List<RetrievalCandidate> found = store.findBest(QUERY, MODEL, Set.of(SECOND), 50);

        assertThat(found).extracting(RetrievalCandidate::contentId).containsExactly(SECOND);
    }

    @ParameterizedTest
    @ValueSource(strings = {"PENDING", "FAILED"})
    void findBest_ShouldSkipItem_WhenSemanticStateIsNotReady(String state) {
        readyItem(FIRST, 0.9);
        readyItem(SECOND, 0.5);
        jdbc.update("""
                UPDATE retrieval_entity
                   SET semantic_state = ?, semantic_ready_at = NULL
                 WHERE content_id = ?
                """, state, FIRST);

        assertThat(findAll()).extracting(RetrievalCandidate::contentId)
                .containsExactly(SECOND);
    }

    @Test
    void findBest_ShouldSkipItem_WhenPassagesHaveAnOlderRevision() {
        readyItem(FIRST, 0.9);
        readyItem(SECOND, 0.5);
        activateLexical(FIRST, 2);
        projections.markReady(FIRST, NOW);

        assertThat(findAll()).extracting(RetrievalCandidate::contentId)
                .containsExactly(SECOND);
    }

    @ParameterizedTest
    @CsvSource({
            "other-model, test-revision",
            "test-model,  other-revision"
    })
    void findBest_ShouldSkipPassage_WhenItWasMadeByAnotherModel(
            String modelId, String revision) {
        readyItem(FIRST, 0.9);

        List<RetrievalCandidate> found = store.findBest(
                QUERY, new EmbeddingModel(modelId, revision), ALL_IDS, 50);

        assertThat(found).isEmpty();
    }

    @Test
    void findBest_ShouldReturnSameOrder_WhenRunTwice() {
        readyItem(THIRD, 0.7);
        readyItem(FIRST, 0.7, 0.7);
        readyItem(SECOND, 0.9);

        assertThat(findAll()).isEqualTo(findAll());
    }

    private List<RetrievalCandidate> findAll() {
        return store.findBest(QUERY, MODEL, ALL_IDS, 50);
    }

    /** Saves an item with one ready passage for each similarity to the query. */
    private void readyItem(UUID id, double... similarities) {
        ContentTestData.insertArticle(
                jdbc, id, "item-" + id, "A title", PublicationStatus.DRAFT);
        activateLexical(id, 1);
        List<Passage> passages = IntStream.range(0, similarities.length)
                .mapToObj(ordinal -> passage(ordinal, "Passage " + ordinal))
                .toList();
        List<Embedding> vectors = Arrays.stream(similarities)
                .mapToObj(SemanticSearchStoreIT::vectorWithSimilarity)
                .toList();
        projections.replacePassages(id, 1, MODEL, passages, vectors, NOW);
        projections.markReady(id, NOW);
    }

    private void activateLexical(UUID id, long revision) {
        lexicalStore.upsertEntity(id, revision, 3,
                new LexicalDocument(ContentType.ARTICLE, "A title", "", "A title",
                        "", "", "", "", null, List.of()),
                NOW);
    }

    // The query is axis 0, so the first number is the cosine similarity.
    private static Embedding vectorWithSimilarity(double similarity) {
        float[] values = new float[Embedding.DIMENSION];
        values[0] = (float) similarity;
        values[1] = (float) Math.sqrt(1 - similarity * similarity);
        return new Embedding(values);
    }
}
