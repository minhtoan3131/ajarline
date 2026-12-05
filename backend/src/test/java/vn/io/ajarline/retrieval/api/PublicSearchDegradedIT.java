package vn.io.ajarline.retrieval.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import vn.io.ajarline.administration.api.AbstractAdminAuthenticationIT;
import vn.io.ajarline.content.contract.ArticleContentInput;
import vn.io.ajarline.content.contract.ArticleCreator;
import vn.io.ajarline.publication.contract.ContentPublisher;
import vn.io.ajarline.retrieval.application.ProjectionWorker;
import vn.io.ajarline.support.FakeEmbeddingService;
import vn.io.ajarline.support.FakeEmbeddingTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.ProjectionRunner;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "ajarline.projection.worker.enabled=false",
                "ajarline.search.default-policy=S2"
        })
@Import({
        PostgreSqlTestConfiguration.class,
        FakeEmbeddingTestConfiguration.class,
        AbstractAdminAuthenticationIT.ProbeConfiguration.class
})
class PublicSearchDegradedIT extends AbstractAdminAuthenticationIT {

    private static final String SEARCH = "/api/v1/search?q=kotlin";

    @Autowired private ArticleCreator articleCreator;
    @Autowired private ContentPublisher publisher;
    @Autowired private ProjectionWorker worker;
    @Autowired private FakeEmbeddingService embeddings;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void prepare() {
        deleteRows();
        embeddings.reset();
        publishArticle();
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    void search_ShouldFindByWordsAsDegraded_WhenTheModelIsUnavailable() throws Exception {
        embeddings.makeUnavailable();

        HttpResponse<String> response = new Browser().get(SEARCH);

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.propertyNames()).containsExactlyInAnyOrder(
                "query", "filters", "page", "size", "hasMore", "noRelevantResult",
                "degraded", "results");
        assertThat(body.get("degraded").asBoolean()).isTrue();
        assertThat(body.get("results")).hasSize(1);
        assertThat(body.get("results").get(0).propertyNames()).containsExactlyInAnyOrder(
                "id", "type", "slug", "title", "summary", "cover",
                "topics", "publishedAt", "updatedAt", "context");
    }

    // The fake vectors of two different texts are far apart. So the semantic search
    // finds nothing, while a search by words would find the article.
    @Test
    void search_ShouldNotBeDegraded_WhenTheSemanticSearchRuns() throws Exception {
        HttpResponse<String> response = new Browser().get(SEARCH);

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("degraded").asBoolean()).isFalse();
        assertThat(body.get("noRelevantResult").asBoolean()).isTrue();
        assertThat(body.get("results")).isEmpty();
    }

    /** Creates one public Article and builds its search data. */
    private void publishArticle() {
        UUID id = articleCreator.create(new ArticleContentInput(
                "Kotlin coroutines", "kotlin-coroutines", "A summary", "A body",
                List.of())).id();
        publisher.publish(id, 1);
        ProjectionRunner.runAll(worker, jdbc);
    }
}
