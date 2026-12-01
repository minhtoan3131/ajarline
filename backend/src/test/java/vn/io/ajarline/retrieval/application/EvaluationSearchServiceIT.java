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
import vn.io.ajarline.retrieval.contract.EvaluationResult;
import vn.io.ajarline.retrieval.contract.EvaluationSearch;
import vn.io.ajarline.retrieval.contract.SearchPolicy;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.FakeEmbeddingService;
import vn.io.ajarline.support.FakeEmbeddingTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.ProjectionRunner;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.io.ajarline.support.PassageTestData.MODEL;

@SpringBootTest(properties = "ajarline.projection.worker.enabled=false")
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class,
        FakeEmbeddingTestConfiguration.class})
class EvaluationSearchServiceIT {

    private static final String QUERY = "kafka retention";
    private static final Set<ContentType> ALL_TYPES = EnumSet.allOf(ContentType.class);

    @Autowired private EvaluationSearch evaluation;
    @Autowired private ArticleCreator articleCreator;
    @Autowired private ContentPublisher publisher;
    @Autowired private ProjectionWorker worker;
    @Autowired private FakeEmbeddingService embeddings;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void publishAnArticle() {
        deleteRows();
        embeddings.reset();
        UUID id = articleCreator.create(new ArticleContentInput(
                "Kafka retention", "kafka-retention", "A summary", "A body", List.of())).id();
        publisher.publish(id, 1);
        ProjectionRunner.runAll(worker, jdbc);
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    void run_ShouldReturnIdsAndVersions_WhenPolicyIsS1() {
        EvaluationResult result = evaluation.run(QUERY, ALL_TYPES, SearchPolicy.S1);

        assertThat(result.ids()).hasSize(1);
        assertThat(result.policyRan()).isEqualTo(SearchPolicy.S1);
        assertThat(result.degraded()).isFalse();
        assertThat(result.configVersion()).isEqualTo(RetrievalConfig.current().version());
        assertThat(result.vocabularyVersion()).isNotNull();
        assertThat(result.modelRevision()).isNull();
    }

    @Test
    void run_ShouldNameTheModel_WhenPolicyUsesMeaning() {
        EvaluationResult result = evaluation.run(QUERY, ALL_TYPES, SearchPolicy.S3);

        assertThat(result.policyRan()).isEqualTo(SearchPolicy.S3);
        assertThat(result.degraded()).isFalse();
        assertThat(result.modelRevision()).isEqualTo(MODEL.revision());
    }

    @Test
    void run_ShouldMarkDegraded_WhenTheModelIsNotAvailable() {
        embeddings.makeUnavailable();

        EvaluationResult result = evaluation.run(QUERY, ALL_TYPES, SearchPolicy.S3);

        assertThat(result.policyRan()).isEqualTo(SearchPolicy.S1);
        assertThat(result.degraded()).isTrue();
        assertThat(result.modelRevision()).isNull();
    }

    @Test
    void run_ShouldRunComparisonPolicy_WhenPolicyIsS0() {
        EvaluationResult result = evaluation.run(QUERY, ALL_TYPES, SearchPolicy.S0);

        assertThat(result.ids()).hasSize(1);
        assertThat(result.policyRan()).isEqualTo(SearchPolicy.S0);
        assertThat(result.degraded()).isFalse();
    }
}
