package vn.io.ajarline.retrieval.api;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.io.ajarline.content.contract.PublicationStatus.PUBLISHED;
import static vn.io.ajarline.support.ContentTestData.insertArticle;
import static vn.io.ajarline.support.TopicTestData.insertAssignment;
import static vn.io.ajarline.support.TopicTestData.insertTopic;
import static vn.io.ajarline.support.TopicTestData.uuid;

import java.net.URLEncoder;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import vn.io.ajarline.administration.api.AbstractAdminAuthenticationIT;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
        PostgreSqlTestConfiguration.class,
        AbstractAdminAuthenticationIT.ProbeConfiguration.class
})
class PublicSearchApiIT extends AbstractAdminAuthenticationIT {

    private static final String SEARCH = "/api/v1/search";

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void prepare() {
        jdbc.update("DELETE FROM content_item");
        jdbc.update("DELETE FROM topic");
        insertTopic(jdbc, uuid(11), "java", "Java", true);
    }

    @Test
    void search_ShouldReturnExactShape_WhenAnArticleMatches() throws Exception {
        insertArticle(jdbc, uuid(1), "kotlin-coroutines", "Kotlin coroutines", PUBLISHED);
        insertAssignment(jdbc, uuid(1), uuid(11));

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
                "id", "type", "slug", "title", "summary",
                "topics", "publishedAt", "updatedAt", "context");
        assertThat(result.get("type").asString()).isEqualTo("article");
        assertThat(result.get("slug").asString()).isEqualTo("kotlin-coroutines");
        assertThat(result.get("topics").get(0).propertyNames())
                .containsExactlyInAnyOrder("id", "slug", "name");
        assertThat(result.get("context").propertyNames()).containsExactlyInAnyOrder("series", "module");
        assertThat(result.get("context").get("series").isNull()).isTrue();
        assertThat(result.get("context").get("module").isNull()).isTrue();
    }

    @Test
    void search_ShouldMirrorTheFiltersAndFlags_WhenNothingMatches() throws Exception {
        insertArticle(jdbc, uuid(1), "kotlin-coroutines", "Kotlin coroutines", PUBLISHED);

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
        insertArticle(jdbc, uuid(1), "kotlin-coroutines", "Kotlin coroutines", PUBLISHED);
        Browser browser = new Browser();
        assertThat(JSON.readTree(browser.get(SEARCH + "?q=kotlin").body()).get("results")).hasSize(1);

        jdbc.update("UPDATE content_item SET status = 'UNPUBLISHED', unpublished_at = now() WHERE id = ?",
                uuid(1));
        HttpResponse<String> after = browser.get(SEARCH + "?q=kotlin");

        assertThat(after.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
        JsonNode body = JSON.readTree(after.body());
        assertThat(body.get("results")).isEmpty();
        assertThat(body.get("noRelevantResult").asBoolean()).isTrue();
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

    private static String encoded(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
