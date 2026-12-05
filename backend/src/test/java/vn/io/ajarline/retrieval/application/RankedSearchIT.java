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
import vn.io.ajarline.content.contract.ArticlePlacement;
import vn.io.ajarline.content.contract.ContentRecordInput;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.NewsContentInput;
import vn.io.ajarline.content.contract.NewsCreator;
import vn.io.ajarline.content.contract.NewsSource;
import vn.io.ajarline.learning.contract.ModuleContentInput;
import vn.io.ajarline.learning.contract.ModuleCreator;
import vn.io.ajarline.learning.contract.SeriesContentInput;
import vn.io.ajarline.learning.contract.SeriesCreator;
import vn.io.ajarline.publication.contract.ContentPublisher;
import vn.io.ajarline.retrieval.contract.SearchPolicy;
import vn.io.ajarline.retrieval.model.SearchRequest;
import vn.io.ajarline.retrieval.query.QueryAnalyzer;
import vn.io.ajarline.retrieval.semantic.Embedding;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.FakeEmbeddingService;
import vn.io.ajarline.support.FakeEmbeddingTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MutableClock;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.ProjectionRunner;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "ajarline.projection.worker.enabled=false")
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class,
        FakeEmbeddingTestConfiguration.class})
class RankedSearchIT {

    private static final Instant NOW = Instant.parse("2026-11-30T00:00:00Z");
    private static final String LEARNING_QUERY = "học kafka từ đầu";
    private static final String NEWS_QUERY = "kafka mới nhất";
    private static final double UNRELATED = 0.1;

    @Autowired private SearchService searchService;
    @Autowired private QueryAnalyzer analyzer;
    @Autowired private SeriesCreator seriesCreator;
    @Autowired private ModuleCreator moduleCreator;
    @Autowired private ArticleCreator articleCreator;
    @Autowired private NewsCreator newsCreator;
    @Autowired private ContentPublisher publisher;
    @Autowired private ProjectionWorker worker;
    @Autowired private FakeEmbeddingService embeddings;
    @Autowired private MutableClock clock;
    @Autowired private JdbcTemplate jdbc;

    private UUID series;
    private UUID firstModule;
    private UUID firstArticle;
    private UUID advancedArticle;
    private UUID oldNews;
    private UUID newNews;
    private UUID offTopic;

    @BeforeEach
    void prepare() {
        deleteRows();
        embeddings.reset();
        clock.set(NOW);

        series = series("hoc-kafka", "Học Kafka");
        firstModule = module("nhap-mon", "Học Kafka: nhập môn", 1);
        UUID laterModule = module("production", "Kafka trong production", 2);
        firstArticle = article("cu-phap", "Học Kafka: cú pháp", firstModule, 1);
        advancedArticle = article(
                "nang-cao", "Kafka nâng cao: học tuning từ đầu", firstModule, 2);
        UUID laterArticle = article("van-hanh", "Vận hành cluster", laterModule, 1);
        publish(firstArticle);
        publish(advancedArticle);
        publish(laterArticle);
        publish(firstModule);
        publish(laterModule);
        publish(series);

        oldNews = news("tin-cu", "Kafka mới nhất đợt trước", Duration.ofDays(300));
        newNews = news("tin-moi", "Kafka mới đợt này", Duration.ofDays(1));
        offTopic = article("nau-pho", "Nấu phở tại nhà", null, 0);
        publish(offTopic);

        ProjectionRunner.runAll(worker, jdbc);
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    void search_ShouldPutStartingPointsFirst_WhenTheQueryAsksToLearn() {
        setSimilarities(LEARNING_QUERY, Map.of(
                advancedArticle, 0.99,
                series, 0.9,
                firstModule, 0.85,
                firstArticle, 0.8));

        SearchOutcome merged = search(LEARNING_QUERY, SearchPolicy.S3);
        SearchOutcome exact = search(LEARNING_QUERY, SearchPolicy.S4);
        SearchOutcome full = search(LEARNING_QUERY, SearchPolicy.S5);

        assertThat(ids(merged).getFirst()).isEqualTo(advancedArticle);
        assertThat(ids(full)).containsSubsequence(series, advancedArticle);
        assertThat(ids(full)).containsSubsequence(firstModule, advancedArticle);
        assertThat(ids(full)).doesNotContain(offTopic);
        assertThat(ids(exact)).containsExactlyInAnyOrderElementsOf(ids(merged));
        assertThat(ids(full)).containsExactlyInAnyOrderElementsOf(ids(merged));
        assertThat(full.degraded()).isFalse();
        assertThat(full.trace().policy()).isEqualTo("S5");
        assertThat(full.trace().rerankNow()).isNull();
    }

    @Test
    void search_ShouldPutNewerNewsFirst_WhenTheQueryAsksForSomethingNew() {
        setSimilarities(NEWS_QUERY, Map.of(oldNews, 0.95, newNews, 0.9));

        SearchOutcome merged = search(NEWS_QUERY, SearchPolicy.S3);
        SearchOutcome exact = search(NEWS_QUERY, SearchPolicy.S4);
        SearchOutcome full = search(NEWS_QUERY, SearchPolicy.S5);

        assertThat(ids(merged)).containsSubsequence(oldNews, newNews);
        assertThat(ids(full)).containsSubsequence(newNews, oldNews);
        assertThat(ids(full)).doesNotContain(offTopic);
        assertThat(ids(exact)).containsExactlyInAnyOrderElementsOf(ids(merged));
        assertThat(ids(full)).containsExactlyInAnyOrderElementsOf(ids(merged));
        assertThat(full.trace().rerankNow()).isEqualTo(NOW);
    }

    private SearchOutcome search(String query, SearchPolicy policy) {
        return searchService.search(
                new SearchRequest("a-request", query,
                        EnumSet.allOf(ContentType.class), 0, 10),
                policy);
    }

    private UUID series(String slug, String title) {
        return seriesCreator.create(new SeriesContentInput(
                record(slug, title), "# Overview")).record().id();
    }

    private UUID module(String slug, String title, int position) {
        return moduleCreator.create(new ModuleContentInput(
                record(slug, title), "# Overview", series, position)).record().id();
    }

    /** A null module gives a standalone Article. */
    private UUID article(String slug, String title, UUID moduleId, int position) {
        ArticlePlacement placement =
                moduleId == null ? null : new ArticlePlacement(moduleId, position);
        return articleCreator.create(new ArticleContentInput(
                title, slug, "A summary", "A quiet body", List.of(), placement)).id();
    }

    private UUID news(String slug, String title, Duration age) {
        UUID id = newsCreator.create(new NewsContentInput(
                record(slug, title), "A quiet body",
                new NewsSource("A source", "https://example.com/" + slug,
                        NOW.minus(age)))).record().id();
        publish(id);
        return id;
    }

    private static ContentRecordInput record(String slug, String title) {
        return new ContentRecordInput(title, slug, "A summary", List.of(), vn.io.ajarline.content.contract.CoverSelection.keep());
    }

    // Adding a child raises the revision of its parent, so it is read just before.
    private void publish(UUID id) {
        long revision = jdbc.queryForObject(
                "SELECT revision FROM content_item WHERE id = ?", Long.class, id);
        publisher.publish(id, revision);
    }

    /** Gives every item that is not listed a low similarity to the query. */
    private void setSimilarities(String query, Map<UUID, Double> near) {
        Embedding embedded = embeddings.embedQuery(analyzer.analyze(query).normalized());
        for (UUID id : jdbc.queryForList("SELECT id FROM content_item", UUID.class)) {
            double similarity = near.getOrDefault(id, UNRELATED);
            jdbc.update(
                    "UPDATE retrieval_passage SET embedding = CAST(? AS vector) "
                            + "WHERE content_id = ?",
                    Arrays.toString(vectorNear(embedded, similarity)), id);
        }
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

    private static List<UUID> ids(SearchOutcome outcome) {
        return outcome.page().items().stream()
                .map(entry -> entry.content().id())
                .toList();
    }
}
