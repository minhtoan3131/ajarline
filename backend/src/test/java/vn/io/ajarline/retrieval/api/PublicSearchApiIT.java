package vn.io.ajarline.retrieval.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static vn.io.ajarline.support.TopicTestData.insertTopic;
import static vn.io.ajarline.support.TopicTestData.uuid;

import java.net.URLEncoder;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;
import vn.io.ajarline.administration.api.AbstractAdminAuthenticationIT;
import vn.io.ajarline.content.contract.ArticleContentInput;
import vn.io.ajarline.content.contract.ArticleCreator;
import vn.io.ajarline.publication.contract.ContentPublisher;
import vn.io.ajarline.publication.contract.ContentUnpublisher;
import vn.io.ajarline.retrieval.application.LexicalCandidateService;
import vn.io.ajarline.retrieval.application.ProjectionWorker;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.ProjectionRunner;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        // Pinned to S1: this test checks the response of the search by words. The test
        // environment has no model, so a hybrid default would answer as degraded.
        properties = {
                "ajarline.projection.worker.enabled=false",
                "ajarline.search.default-policy=S1"
        })
@Import({
        PostgreSqlTestConfiguration.class,
        AbstractAdminAuthenticationIT.ProbeConfiguration.class
})
class PublicSearchApiIT extends AbstractAdminAuthenticationIT {

    private static final String SEARCH = "/api/v1/search";

    @Autowired private ArticleCreator articleCreator;
    @Autowired private ContentPublisher publisher;
    @Autowired private ContentUnpublisher unpublisher;
    @Autowired private ProjectionWorker worker;
    @Autowired private JdbcTemplate jdbc;

    @MockitoSpyBean private LexicalCandidateService candidates;

    @BeforeEach
    void prepare() {
        deleteRows();
        insertTopic(jdbc, uuid(11), "java", "Java", true);
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
        jdbc.update("DELETE FROM topic");
    }

    @Test
    void search_ShouldReturnExactShape_WhenAnArticleMatches() throws Exception {
        publishedArticle(List.of(uuid(11)));

        HttpResponse<String> response = new Browser().get(SEARCH + "?q=kotlin");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type").orElse(""))
                .startsWith("application/json");
        assertThat(response.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.propertyNames()).containsExactlyInAnyOrder(
                "query", "filters", "page", "size", "hasMore", "noRelevantResult", "degraded", "results");
        assertThat(body.get("query").asString()).isEqualTo("kotlin");
        assertThat(body.get("filters").propertyNames()).containsExactly("types");
        assertThat(body.get("filters").get("types")).isEmpty();
        assertThat(body.get("page").asInt()).isZero();
        assertThat(body.get("size").asInt()).isEqualTo(10);
        assertThat(body.get("hasMore").asBoolean()).isFalse();
        assertThat(body.get("noRelevantResult").asBoolean()).isFalse();
        assertThat(body.get("degraded").asBoolean()).isFalse();

        JsonNode result = body.get("results").get(0);
        assertThat(result.propertyNames()).containsExactlyInAnyOrder(
                "id", "type", "slug", "title", "summary", "cover",
                "topics", "publishedAt", "updatedAt", "context");
        assertThat(result.get("type").asString()).isEqualTo("article");
        assertThat(result.get("slug").asString()).isEqualTo("kotlin-coroutines");
        assertThat(result.get("topics").get(0).propertyNames())
                .containsExactlyInAnyOrder("id", "slug", "name", "picture");
        assertThat(result.get("context").propertyNames()).containsExactlyInAnyOrder("series", "module");
        assertThat(result.get("context").get("series").isNull()).isTrue();
        assertThat(result.get("context").get("module").isNull()).isTrue();
    }

    @Test
    void search_ShouldMirrorTheFiltersAndFlags_WhenNothingMatches() throws Exception {
        publishedArticle(List.of());

        JsonNode body = JSON.readTree(
                new Browser().get(SEARCH + "?q=" + encoded("cách nuôi cá cảnh") + "&types=news,article").body());

        assertThat(body.get("query").asString()).isEqualTo("cách nuôi cá cảnh");
        assertThat(body.get("filters").get("types")).extracting(JsonNode::asString)
                .containsExactly("news", "article");
        assertThat(body.get("results")).isEmpty();
        assertThat(body.get("noRelevantResult").asBoolean()).isTrue();
        assertThat(body.get("hasMore").asBoolean()).isFalse();
        assertThat(body.get("degraded").asBoolean()).isFalse();
    }

    @Test
    void search_ShouldNoLongerFindTheItem_WhenItIsUnpublished() throws Exception {
        UUID id = publishedArticle(List.of());
        Browser browser = new Browser();
        assertThat(JSON.readTree(browser.get(SEARCH + "?q=kotlin").body()).get("results")).hasSize(1);

        // Publishing raised the revision to 2.
        unpublisher.unpublish(id, 2);
        HttpResponse<String> after = browser.get(SEARCH + "?q=kotlin");

        assertThat(after.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
        JsonNode body = JSON.readTree(after.body());
        assertThat(body.get("results")).isEmpty();
        assertThat(body.get("noRelevantResult").asBoolean()).isTrue();
    }

    @Test
    void search_ShouldReturnUnavailable_WhenDataCannotBeRead() throws Exception {
        doThrow(new DataAccessResourceFailureException("internal-database-detail"))
                .when(candidates).find(any(), any());

        HttpResponse<String> response = new Browser().get(SEARCH + "?q=kotlin");

        assertThat(response.statusCode()).isEqualTo(503);
        assertThat(response.headers().firstValue("Content-Type").orElse(""))
                .startsWith("application/problem+json");
        assertThat(response.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
        assertThat(response.body()).doesNotContain("internal-database-detail");
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("code").asString()).isEqualTo("RETRIEVAL_UNAVAILABLE");
        assertThat(body.has("results")).isFalse();
    }

    @Test
    void search_ShouldReturnInternalError_WhenTheCodeFails() throws Exception {
        doThrow(new IllegalStateException("internal-bug-detail"))
                .when(candidates).find(any(), any());

        HttpResponse<String> response = new Browser().get(SEARCH + "?q=kotlin");

        assertThat(response.statusCode()).isEqualTo(500);
        assertThat(response.body()).doesNotContain("internal-bug-detail");
        assertThat(JSON.readTree(response.body()).get("code").asString())
                .isEqualTo("INTERNAL_ERROR");
    }

    @ParameterizedTest(name = "[{index}] ?{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "size=10                           | INVALID_SEARCH_QUERY",
            "q=%20%20                          | INVALID_SEARCH_QUERY",
            "q=kotlin&types=abc                | INVALID_RESULT_TYPE",
            "q=kotlin&types=article,article    | INVALID_RESULT_TYPE",
            "q=kotlin&page=-1                  | INVALID_PAGE",
            "q=kotlin&size=51                  | INVALID_PAGE_SIZE",
            "q=%20&types=abc&page=-1&size=0    | INVALID_SEARCH_QUERY"
    })
    void search_ShouldReturnTheCodeOfTheFirstWrongValue_WhenTheQueryIsInvalid(
            String query, String code) throws Exception {
        HttpResponse<String> response = new Browser().get(SEARCH + "?" + query);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.headers().firstValue("Content-Type").orElse(""))
                .startsWith("application/problem+json");
        assertThat(JSON.readTree(response.body()).get("code").asString()).isEqualTo(code);
    }

    /** Creates one public Article and builds its search data. */
    private UUID publishedArticle(List<UUID> topicIds) {
        UUID id = articleCreator.create(new ArticleContentInput(
                "Kotlin coroutines", "kotlin-coroutines", "A summary", "A body", topicIds)).id();
        publisher.publish(id, 1);
        ProjectionRunner.runAll(worker, jdbc);
        return id;
    }

    private static String encoded(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
