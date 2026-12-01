package vn.io.ajarline.evaluation.application;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;
import vn.io.ajarline.content.contract.ArticleContentInput;
import vn.io.ajarline.content.contract.ArticleCreator;
import vn.io.ajarline.evaluation.model.DatasetSplit;
import vn.io.ajarline.publication.contract.ContentPublisher;
import vn.io.ajarline.retrieval.contract.CorpusProjection;
import vn.io.ajarline.retrieval.contract.EvaluationConfigInfo;
import vn.io.ajarline.retrieval.contract.EvaluationSearch;
import vn.io.ajarline.retrieval.contract.SearchPolicy;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.FakeEmbeddingService;
import vn.io.ajarline.support.FakeEmbeddingTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "ajarline.projection.worker.enabled=true",
        "ajarline.projection.worker.delay=100ms"
})
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class,
        FakeEmbeddingTestConfiguration.class})
class EvaluationRunnerIT {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String CHECKSUM = "e".repeat(64);

    @TempDir
    Path directory;

    @Autowired private CorpusProjection corpus;
    @Autowired private EvaluationSearch search;
    @Autowired private EvaluationConfigInfo configInfo;
    @Autowired private DatasetReader datasets;
    @Autowired private ReportWriter writer;
    @Autowired private Clock clock;
    @Autowired private ArticleCreator articleCreator;
    @Autowired private ContentPublisher publisher;
    @Autowired private FakeEmbeddingService embeddings;
    @Autowired private JdbcTemplate jdbc;

    private UUID retention;
    private UUID consumers;

    @BeforeEach
    void publishArticles() throws IOException {
        deleteRows();
        embeddings.reset();
        retention = publishedArticle("Kafka retention", "kafka-retention",
                "How long Kafka keeps the messages of a topic");
        consumers = publishedArticle("Kafka consumer groups", "kafka-consumer-groups",
                "How consumers share the partitions of a topic");
        publishedArticle("Cooking noodles", "cooking-noodles", "Boil the water first");
        Files.writeString(directory.resolve("corpus.sql.sha256"), CHECKSUM + "  corpus.sql\n");
        Files.writeString(directory.resolve("cases.yaml"), """
                datasetRevision: 1
                corpusChecksum: "%s"
                cases:
                  - id: retention-case
                    query: kafka retention
                    allowedResultTypes: [ARTICLE]
                    category: exact
                    judgments:
                      - {contentId: "%s", relevance: HIGHLY_RELEVANT}
                      - {contentId: "%s", relevance: ACCEPTABLE}
                  - id: no-answer
                    query: zzzz qqqq
                    allowedResultTypes: [ARTICLE]
                    category: no-result
                    expectNoResult: true
                """.formatted(CHECKSUM, retention, consumers));
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    void evaluate_ShouldWriteTheReportOfEverySearchPolicy_WhenTheCorpusIsReady() throws IOException {
        int exit = runner("first", false).evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.OK);
        JsonNode report = readReport("first");
        assertThat(report.get("input").get("policies").size()).isEqualTo(6);
        assertThat(report.get("input").get("publicItems").asInt()).isEqualTo(3);
        assertThat(report.get("overall").size()).isEqualTo(6);
        assertThat(report.get("cases").size()).isEqualTo(12);
        assertThat(report.get("degradedCases").size()).isZero();
        assertThat(report.get("input").get("configVersion").asString()).startsWith("m1-");
        assertThat(report.get("input").get("split").asString()).isEqualTo("ALL");
        assertThat(report.get("input").get("configChanges").size()).isZero();
    }

    @Test
    void evaluate_ShouldNotWriteTheTextOfTheContent_WhenTheReportIsWritten() throws IOException {
        runner("first", false).evaluate();

        try (Stream<Path> files = Files.list(directory.resolve("first"))) {
            for (Path file : files.toList()) {
                assertThat(Files.readString(file).toLowerCase()).doesNotContain("kafka", "noodles");
            }
        }
    }

    @Test
    void evaluate_ShouldGiveTheSameReportExceptRunInfo_WhenTheSameInputRunsTwice() throws IOException {
        runner("first", false).evaluate();
        runner("second", false).evaluate();

        assertThat(withoutRunInfo("first")).isEqualTo(withoutRunInfo("second"));
    }

    @Test
    void evaluate_ShouldFindTheSameIds_WhenTheRepeatCheckIsOn() throws IOException {
        int exit = runner("first", true).evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.OK);
        assertThat(readReport("first").get("repeatCheck").asString()).isEqualTo("SAME");
    }

    private EvaluationRunner runner(String reportFolder, boolean repeat) {
        EvaluationProperties properties = new EvaluationProperties(
                directory.resolve("cases.yaml"),
                directory.resolve("corpus.sql.sha256"),
                List.of(SearchPolicy.values()),
                directory.resolve(reportFolder),
                Duration.ofSeconds(60),
                repeat,
                "test-commit", DatasetSplit.ALL);
        return new EvaluationRunner(properties, datasets, corpus, search, configInfo, writer, clock);
    }

    private UUID publishedArticle(String title, String slug, String body) {
        UUID id = articleCreator.create(new ArticleContentInput(
                title, slug, "A summary", body, List.of())).id();
        publisher.publish(id, 1);
        return id;
    }

    private JsonNode readReport(String reportFolder) throws IOException {
        try (Stream<Path> files = Files.list(directory.resolve(reportFolder))) {
            Path json = files.filter(file -> file.toString().endsWith(".json")).findFirst().orElseThrow();
            return JSON.readTree(Files.readString(json));
        }
    }

    private JsonNode withoutRunInfo(String reportFolder) throws IOException {
        ObjectNode report = (ObjectNode) readReport(reportFolder);
        report.remove("runInfo");
        return report;
    }
}
