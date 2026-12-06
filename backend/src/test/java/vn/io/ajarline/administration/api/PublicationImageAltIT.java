package vn.io.ajarline.administration.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static vn.io.ajarline.content.contract.PublicationStatus.PUBLISHED;
import static vn.io.ajarline.support.NewsTestData.insertNews;
import static vn.io.ajarline.support.TopicTestData.uuid;

import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.content.contract.ArticleContentInput;
import vn.io.ajarline.content.contract.ArticleCreator;
import vn.io.ajarline.content.contract.ArticleEditor;
import vn.io.ajarline.content.contract.ContentFailureCode;
import vn.io.ajarline.content.contract.ContentImageException;
import vn.io.ajarline.content.contract.ContentOperationException;
import vn.io.ajarline.content.contract.ContentRecordInput;
import vn.io.ajarline.content.contract.CoverSelection;
import vn.io.ajarline.content.contract.NewsContentInput;
import vn.io.ajarline.content.contract.NewsCreator;
import vn.io.ajarline.content.contract.NewsEditor;
import vn.io.ajarline.content.contract.NewsSource;
import vn.io.ajarline.learning.contract.ModuleContentInput;
import vn.io.ajarline.learning.contract.ModuleCreator;
import vn.io.ajarline.learning.contract.ModuleEditor;
import vn.io.ajarline.learning.contract.SeriesContentInput;
import vn.io.ajarline.learning.contract.SeriesCreator;
import vn.io.ajarline.learning.contract.SeriesEditor;
import vn.io.ajarline.support.ContentTestData;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import tools.jackson.databind.JsonNode;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({PostgreSqlTestConfiguration.class, MediaStorageTestConfiguration.class,
        AbstractAdminAuthenticationIT.ProbeConfiguration.class})
class PublicationImageAltIT extends AbstractAdminAuthenticationIT {

    private static final String ADMIN_CONTENT = "/api/admin/v1/content";

    @Autowired private ArticleCreator articleCreator;
    @Autowired private ArticleEditor articleEditor;
    @Autowired private NewsCreator newsCreator;
    @Autowired private NewsEditor newsEditor;
    @Autowired private SeriesCreator seriesCreator;
    @Autowired private SeriesEditor seriesEditor;
    @Autowired private ModuleCreator moduleCreator;
    @Autowired private ModuleEditor moduleEditor;
    @Autowired private JdbcTemplate jdbc;

    private UUID imageId;

    @BeforeEach
    void insertAnImage() {
        cleanUp();
        imageId = MediaAssetRows.insert(
                jdbc, MediaAssetRows.sha('a'), "OWN", Instant.parse("2026-12-01T00:00:00Z"), null, null, null);
    }

    @AfterEach
    void cleanUp() {
        LearningTestData.deleteAll(jdbc);
        jdbc.update("DELETE FROM media_deletion");
        jdbc.update("DELETE FROM media_asset");
    }

    @Test
    void publish_ShouldReturn422AndStayDraft_WhenAnArticleImageHasNoAlt() throws Exception {
        UUID id = articleCreator.create(article("an-article", noAlt())).id();

        assertAltRequired(publish(id, 1));
        assertThat(statusOf(id)).isEqualTo("DRAFT");
    }

    @Test
    void publish_ShouldReturn422AndStayDraft_WhenANewsImageHasNoAlt() throws Exception {
        UUID id = newsCreator.create(news("a-news", noAlt())).record().id();

        assertAltRequired(publish(id, 1));
        assertThat(statusOf(id)).isEqualTo("DRAFT");
    }

    @Test
    void publish_ShouldSucceed_WhenEveryImageHasAnAlt() throws Exception {
        UUID article = articleCreator.create(article("an-article", withAlt())).id();
        UUID news = newsCreator.create(news("a-news", withAlt())).record().id();

        assertThat(publish(article, 1).statusCode()).isEqualTo(200);
        assertThat(publish(news, 1).statusCode()).isEqualTo(200);
    }

    @Test
    void publish_ShouldReportTheAltBeforeTheChildRule_WhenASeriesHasNoPublicModule() throws Exception {
        UUID id = seriesCreator.create(series("a-series", noAlt())).record().id();

        assertAltRequired(publish(id, 1));

        seriesEditor.replace(id, 1, series("a-series", withAlt()));
        assertProblem(publish(id, 2), 422, "SERIES_HAS_NO_PUBLIC_MODULE");
    }

    @Test
    void publish_ShouldReportTheAltBeforeTheChildRule_WhenAModuleHasNoPublicArticle() throws Exception {
        UUID seriesId = seriesCreator.create(series("a-series", "# Overview")).record().id();
        UUID id = moduleCreator.create(module(seriesId, noAlt())).record().id();

        assertAltRequired(publish(id, 1));

        moduleEditor.replace(id, 1, module(seriesId, withAlt()));
        assertProblem(publish(id, 2), 422, "MODULE_HAS_NO_PUBLIC_ARTICLE");
    }

    @Test
    void save_ShouldBeRefused_WhenAPublishedArticleImageHasNoAlt() {
        ContentTestData.insertArticle(jdbc, uuid(1), "an-article", "An Article", PUBLISHED);

        assertThatThrownBy(() -> articleEditor.replace(uuid(1), 1, article("an-article", noAlt())))
                .isInstanceOfSatisfying(ContentOperationException.class, this::isAltRequired);
        assertThatCode(() -> articleEditor.replace(uuid(1), 1, article("an-article", withAlt())))
                .doesNotThrowAnyException();
        assertThat(usagesOf(uuid(1))).isEqualTo(1);
    }

    @Test
    void save_ShouldBeRefused_WhenAPublishedNewsImageHasNoAlt() {
        insertNews(jdbc, uuid(2), "a-news", PUBLISHED, "Summary", "# Body", "A source", "https://example.com/story");

        assertThatThrownBy(() -> newsEditor.replace(uuid(2), 1, news("a-news", noAlt())))
                .isInstanceOfSatisfying(ContentOperationException.class, this::isAltRequired);
        assertThatCode(() -> newsEditor.replace(uuid(2), 1, news("a-news", withAlt())))
                .doesNotThrowAnyException();
    }

    @Test
    void save_ShouldBeRefused_WhenAPublishedSeriesImageHasNoAlt() {
        LearningTestData.insertSeries(jdbc, uuid(3), "a-series", PUBLISHED, "# Overview");

        assertThatThrownBy(() -> seriesEditor.replace(uuid(3), 1, series("a-series", noAlt())))
                .isInstanceOfSatisfying(ContentOperationException.class, this::isAltRequired);
        assertThatCode(() -> seriesEditor.replace(uuid(3), 1, series("a-series", withAlt())))
                .doesNotThrowAnyException();
    }

    @Test
    void save_ShouldBeRefused_WhenAPublishedModuleImageHasNoAlt() {
        LearningTestData.insertSeries(jdbc, uuid(4), "a-parent");
        LearningTestData.insertModule(jdbc, uuid(5), "a-module", uuid(4), 1, PUBLISHED, "# Overview");

        assertThatThrownBy(() -> moduleEditor.replace(uuid(5), 1, module(uuid(4), noAlt())))
                .isInstanceOfSatisfying(ContentOperationException.class, this::isAltRequired);
        assertThatCode(() -> moduleEditor.replace(uuid(5), 1, module(uuid(4), withAlt())))
                .doesNotThrowAnyException();
    }

    @Test
    void save_ShouldReportTheSourceFirst_WhenAPublishedArticleHasABadSourceAndNoAlt() {
        ContentTestData.insertArticle(jdbc, uuid(1), "an-article", "An Article", PUBLISHED);
        String body = "![](https://example.com/a.png)\n\n" + noAlt();

        assertThatThrownBy(() -> articleEditor.replace(uuid(1), 1, article("an-article", body)))
                .isInstanceOfSatisfying(ContentImageException.class, failure ->
                        assertThat(failure.code()).isEqualTo(ContentFailureCode.IMAGE_SOURCE_NOT_ALLOWED));
    }

    @Test
    void save_ShouldAcceptAnImageWithoutAlt_WhenTheContentIsADraft() {
        UUID id = articleCreator.create(article("an-article", noAlt())).id();

        assertThatCode(() -> articleEditor.replace(id, 1, article("an-article", noAlt() + "\n\nMore")))
                .doesNotThrowAnyException();
    }

    private boolean isAltRequired(ContentOperationException failure) {
        assertThat(failure.code()).isEqualTo(ContentFailureCode.CONTENT_IMAGE_ALT_REQUIRED);
        return true;
    }

    private HttpResponse<String> publish(UUID id, long revision) throws Exception {
        Browser browser = authenticatedBrowser();
        return browser.post(
                ADMIN_CONTENT + "/" + id + "/publish", null, csrf(browser), "\"" + revision + "\"");
    }

    private static void assertAltRequired(HttpResponse<String> response) {
        assertProblem(response, 422, "CONTENT_IMAGE_ALT_REQUIRED");
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.path("errors").size()).isZero();
    }

    private String statusOf(UUID id) {
        return jdbc.queryForObject("SELECT status FROM content_item WHERE id = ?", String.class, id);
    }

    private long usagesOf(UUID contentId) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM media_usage WHERE content_id = ?", Long.class, contentId);
    }

    private String noAlt() {
        return "![](media:" + imageId + ")";
    }

    private String withAlt() {
        return "![A described image](media:" + imageId + ")";
    }

    private static ContentRecordInput record(String title, String slug) {
        return new ContentRecordInput(title, slug, "Summary", List.of(), CoverSelection.keep());
    }

    private static ArticleContentInput article(String slug, String body) {
        return new ArticleContentInput("An Article", slug, "Summary", body);
    }

    private static NewsContentInput news(String slug, String body) {
        return new NewsContentInput(
                record("A News Item", slug), body, new NewsSource("A source", "https://example.com/story", null));
    }

    private static SeriesContentInput series(String slug, String overview) {
        return new SeriesContentInput(record("A Series", slug), overview);
    }

    private static ModuleContentInput module(UUID seriesId, String overview) {
        return new ModuleContentInput(record("A Module", "a-module"), overview, seriesId, 1);
    }
}
