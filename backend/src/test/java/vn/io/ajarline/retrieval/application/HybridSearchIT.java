package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.content.contract.ArticleContentInput;
import vn.io.ajarline.content.contract.ArticleCreator;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.publication.contract.ContentPublisher;
import vn.io.ajarline.publication.contract.ContentUnpublisher;
import vn.io.ajarline.retrieval.contract.SearchPolicy;
import vn.io.ajarline.retrieval.model.FusionRank;
import vn.io.ajarline.retrieval.model.GateDecision;
import vn.io.ajarline.retrieval.model.SearchRequest;
import vn.io.ajarline.retrieval.query.QueryAnalyzer;
import vn.io.ajarline.retrieval.semantic.Embedding;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.FakeEmbeddingService;
import vn.io.ajarline.support.FakeEmbeddingTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.ProjectionRunner;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static vn.io.ajarline.support.PassageTestData.MODEL;

@SpringBootTest(properties = "ajarline.projection.worker.enabled=false")
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class,
        FakeEmbeddingTestConfiguration.class})
class HybridSearchIT {

    private static final String QUERY = "kafka retention policy settings";

    @Autowired private SearchService searchService;
    @Autowired private QueryAnalyzer analyzer;
    @Autowired private ArticleCreator articleCreator;
    @Autowired private ContentPublisher publisher;
    @Autowired private ContentUnpublisher unpublisher;
    @Autowired private ProjectionWorker worker;
    @Autowired private FakeEmbeddingService embeddings;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void resetDatabase() {
        deleteRows();
        embeddings.reset();
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    void search_ShouldReturnWordAndMeaningMatchesInOneList_WhenPolicyIsHybrid() {
        UUID wordsOnly = publishedArticle("words-only", QUERY, "A body");
        UUID weak = publishedArticle("weak", "Weak note", "Some settings");
        UUID meaningOnly =
                publishedArticle("meaning-only", "Message broker", "A quiet body");
        UUID hidden = publishedArticle("hidden", "Hidden note", "A quiet body");
        ProjectionRunner.runAll(worker, jdbc);
        Embedding query = embeddings.embedQuery(analyzer.analyze(QUERY).normalized());
        setSimilarity(wordsOnly, query, 0.1);
        setSimilarity(weak, query, 0.5);
        setSimilarity(meaningOnly, query, 0.95);
        setSimilarity(hidden, query, 0.99);
        // The worker does not run again, so the passages of this item stay.
        unpublisher.unpublish(hidden, 2);
        assertThat(passageCount(hidden)).isPositive();

        SearchOutcome outcome = searchService.search(
                new SearchRequest("a-request", QUERY,
                        EnumSet.allOf(ContentType.class), 0, 10),
                SearchPolicy.S3);

        assertThat(outcome.degraded()).isFalse();
        assertThat(outcome.trace().policy()).isEqualTo("S3");
        assertThat(outcome.trace().vocabularyVersion()).isNotNull();
        assertThat(outcome.trace().embeddingModel()).isEqualTo(MODEL);
        assertThat(outcome.trace().decisions())
                .extracting(
                        decision -> decision.candidate().contentId(),
                        decision -> decision.candidate().fusion(),
                        GateDecision::passed)
                .containsExactly(
                        tuple(wordsOnly,
                                new FusionRank(1, 3, 1.0 / 61 + 1.0 / 63), true),
                        tuple(weak,
                                new FusionRank(2, 2, 1.0 / 62 + 1.0 / 62), false),
                        tuple(meaningOnly,
                                new FusionRank(null, 1, 1.0 / 61), true));
        assertThat(ids(outcome)).containsExactly(wordsOnly, meaningOnly);
    }

    private UUID publishedArticle(String slug, String title, String body) {
        UUID id = articleCreator.create(new ArticleContentInput(
                title, slug, "A summary", body, List.of())).id();
        publisher.publish(id, 1);
        return id;
    }

    private void setSimilarity(UUID contentId, Embedding query, double similarity) {
        jdbc.update(
                "UPDATE retrieval_passage SET embedding = CAST(? AS vector) "
                        + "WHERE content_id = ?",
                Arrays.toString(vectorNear(query, similarity)), contentId);
    }

    /**
     * Returns a vector of length 1 whose cosine similarity to the query is the given
     * value.
     */
    private static float[] vectorNear(Embedding query, double similarity) {
        float[] along = query.values();
        // Start from the first axis and remove its part along the query.
        double[] side = new double[along.length];
        double squares = 0;
        for (int index = 0; index < along.length; index++) {
            side[index] = (index == 0 ? 1 : 0) - (double) along[0] * along[index];
            squares += side[index] * side[index];
        }
        double sideLength = Math.sqrt(squares);
        double sidePart = Math.sqrt(1 - similarity * similarity);
        float[] result = new float[along.length];
        for (int index = 0; index < along.length; index++) {
            result[index] = (float) (similarity * along[index]
                    + sidePart * side[index] / sideLength);
        }
        return result;
    }

    private long passageCount(UUID contentId) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM retrieval_passage WHERE content_id = ?",
                Long.class, contentId);
    }

    private static List<UUID> ids(SearchOutcome outcome) {
        return outcome.page().items().stream()
                .map(entry -> entry.content().id())
                .toList();
    }
}
