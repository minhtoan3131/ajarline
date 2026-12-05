package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import vn.io.ajarline.content.contract.ArticleContentInput;
import vn.io.ajarline.content.contract.ArticleCreator;
import vn.io.ajarline.content.contract.ArticleEditor;
import vn.io.ajarline.content.contract.ArticlePlacement;
import vn.io.ajarline.content.contract.ArticleRemover;
import vn.io.ajarline.content.contract.ContentRecordInput;
import vn.io.ajarline.content.contract.NewsContentInput;
import vn.io.ajarline.content.contract.NewsCreator;
import vn.io.ajarline.content.contract.NewsEditor;
import vn.io.ajarline.content.contract.NewsSource;
import vn.io.ajarline.content.contract.ProjectionRequestPort;
import vn.io.ajarline.content.contract.ProjectionTarget;
import vn.io.ajarline.learning.contract.ArticleOrderEditor;
import vn.io.ajarline.learning.contract.ModuleContentInput;
import vn.io.ajarline.learning.contract.ModuleCreator;
import vn.io.ajarline.learning.contract.ModuleEditor;
import vn.io.ajarline.learning.contract.ModuleOrderEditor;
import vn.io.ajarline.learning.contract.ModuleRemover;
import vn.io.ajarline.learning.contract.SeriesContentInput;
import vn.io.ajarline.learning.contract.SeriesCreator;
import vn.io.ajarline.learning.contract.SeriesEditor;
import vn.io.ajarline.publication.contract.ContentPublisher;
import vn.io.ajarline.publication.contract.ContentUnpublisher;
import vn.io.ajarline.retrieval.contract.ConceptCreateInput;
import vn.io.ajarline.retrieval.contract.ConceptCreator;
import vn.io.ajarline.retrieval.contract.ConceptExpressionInput;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MutableClock;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.RetrievalTestData;
import vn.io.ajarline.topic.contract.TopicCreateInput;
import vn.io.ajarline.topic.contract.TopicCreator;
import vn.io.ajarline.topic.contract.TopicEditor;
import vn.io.ajarline.topic.contract.TopicUpdateInput;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class})
class ProjectionRequestIT {

    private static final Instant NOW = Instant.parse("2026-11-29T00:00:00Z");

    @Autowired private ArticleCreator articleCreator;
    @Autowired private ArticleEditor articleEditor;
    @Autowired private ArticleRemover articleRemover;
    @Autowired private NewsCreator newsCreator;
    @Autowired private NewsEditor newsEditor;
    @Autowired private SeriesCreator seriesCreator;
    @Autowired private SeriesEditor seriesEditor;
    @Autowired private ModuleCreator moduleCreator;
    @Autowired private ModuleEditor moduleEditor;
    @Autowired private ModuleRemover moduleRemover;
    @Autowired private ModuleOrderEditor moduleOrder;
    @Autowired private ArticleOrderEditor articleOrder;
    @Autowired private ContentPublisher publisher;
    @Autowired private ContentUnpublisher unpublisher;
    @Autowired private TopicCreator topicCreator;
    @Autowired private TopicEditor topicEditor;
    @Autowired private ConceptCreator conceptCreator;
    @Autowired private ProjectionRequestPort projections;
    @Autowired private MutableClock clock;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void resetDatabaseAndClock() {
        deleteRows();
        clock.set(NOW);
    }

    @AfterEach
    void deleteRows() {
        // Other tests delete content only, which fails while a hierarchy row is left.
        LearningTestData.deleteAll(jdbc);
        jdbc.update("DELETE FROM topic");
        RetrievalTestData.deleteAllConcepts(jdbc);
    }

    @Test
    void create_ShouldStorePendingJobForNow_WhenContentIsNew() {
        UUID id = articleCreator.create(article("first", "# Body")).id();

        OffsetDateTime now = NOW.atOffset(ZoneOffset.UTC);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM retrieval_projection_job
                 WHERE content_id = ? AND target_revision = 1
                   AND state = 'PENDING' AND attempt_count = 0
                   AND available_at = ? AND created_at = ?
                """, Long.class, id, now, now)).isEqualTo(1);
    }

    @Test
    void change_ShouldRequestEveryNewRevision_WhenArticleAndNewsChange() {
        UUID topicId = topicCreator.create(new TopicCreateInput("java", "Java", null, true, null)).id();

        UUID articleId = requiringJobs(
                () -> articleCreator.create(article("an-article", "# Body", topicId))).id();
        requiringJobs(() -> articleEditor.replace(
                articleId, revisionOf(articleId), article("an-article", "# New body", topicId)));
        requiringJobs(() -> publisher.publish(articleId, revisionOf(articleId)));
        requiringJobs(() -> unpublisher.unpublish(articleId, revisionOf(articleId)));

        UUID newsId = requiringJobs(
                () -> newsCreator.create(news("a-news", "# Body", topicId))).record().id();
        requiringJobs(() -> newsEditor.replace(
                newsId, revisionOf(newsId), news("a-news", "# New body", topicId)));
        requiringJobs(() -> publisher.publish(newsId, revisionOf(newsId)));
        requiringJobs(() -> unpublisher.unpublish(newsId, revisionOf(newsId)));

        requiringJobs(() -> topicEditor.replace(
                topicId, new TopicUpdateInput("Java platform", null, true, null)));
    }

    @Test
    void change_ShouldRequestEveryNewRevision_WhenHierarchyChanges() {
        UUID seriesId = requiringJobs(
                () -> seriesCreator.create(series("# Overview"))).record().id();
        requiringJobs(() -> seriesEditor.replace(
                seriesId, revisionOf(seriesId), series("# New overview")));
        UUID firstModule = requiringJobs(
                () -> moduleCreator.create(module("first-module", seriesId, 1))).record().id();
        // The new Module takes position 1, so the first one moves down.
        UUID secondModule = requiringJobs(
                () -> moduleCreator.create(module("second-module", seriesId, 1))).record().id();
        UUID firstArticle = requiringJobs(
                () -> articleCreator.create(articleIn("first-article", firstModule, 1))).id();
        UUID secondArticle = requiringJobs(
                () -> articleCreator.create(articleIn("second-article", firstModule, 2))).id();

        requiringJobs(() -> articleOrder.reorderArticles(
                firstModule, revisionOf(firstModule), List.of(secondArticle, firstArticle)));
        requiringJobs(() -> moduleOrder.reorderModules(
                seriesId, revisionOf(seriesId), List.of(firstModule, secondModule)));
        requiringJobs(() -> articleEditor.replace(
                secondArticle, revisionOf(secondArticle),
                articleIn("second-article", secondModule, 1)));
        requiringJobs(() -> moduleEditor.replace(
                secondModule, revisionOf(secondModule), module("second-module", seriesId, 1)));

        requiringJobs(() -> publisher.publish(firstArticle, revisionOf(firstArticle)));
        requiringJobs(() -> publisher.publish(firstModule, revisionOf(firstModule)));
        requiringJobs(() -> publisher.publish(seriesId, revisionOf(seriesId)));
        requiringJobs(() -> unpublisher.unpublish(seriesId, revisionOf(seriesId)));
    }

    @Test
    void delete_ShouldDropOwnJobsAndRequestParents_WhenDraftsAreRemoved() {
        UUID seriesId = seriesCreator.create(series("# Overview")).record().id();
        UUID moduleId = moduleCreator.create(module("a-module", seriesId, 1)).record().id();
        UUID articleId = articleCreator.create(articleIn("an-article", moduleId, 1)).id();

        articleRemover.delete(articleId, revisionOf(articleId));

        assertThat(jobCountOf(articleId)).isZero();
        assertEveryContentHasCurrentJob();
        long seriesJobs = jobCountOf(seriesId);

        moduleRemover.delete(moduleId, revisionOf(moduleId));

        assertThat(jobCountOf(moduleId)).isZero();
        assertThat(jobCountOf(seriesId)).isEqualTo(seriesJobs + 1);
        assertEveryContentHasCurrentJob();
    }

    @Test
    void change_ShouldRequestNothing_WhenNoRevisionRises() {
        UUID topicId = topicCreator.create(new TopicCreateInput("java", "Java", null, true, null)).id();
        UUID seriesId = seriesCreator.create(series("# Overview")).record().id();
        UUID moduleId = moduleCreator.create(module("a-module", seriesId, 1)).record().id();
        UUID articleId = articleCreator.create(article("an-article", "# Body", topicId)).id();
        UUID newsId = newsCreator.create(news("a-news", "# Body", topicId)).record().id();

        requiringNoJob(() -> articleEditor.replace(
                articleId, revisionOf(articleId), article("an-article", "# Body", topicId)));
        requiringNoJob(() -> newsEditor.replace(
                newsId, revisionOf(newsId), news("a-news", "# Body", topicId)));
        requiringNoJob(() -> seriesEditor.replace(
                seriesId, revisionOf(seriesId), series("# Overview")));
        requiringNoJob(() -> moduleEditor.replace(
                moduleId, revisionOf(moduleId), module("a-module", seriesId, 1)));
        requiringNoJob(() -> moduleOrder.reorderModules(
                seriesId, revisionOf(seriesId), List.of(moduleId)));

        publisher.publish(articleId, revisionOf(articleId));
        requiringNoJob(() -> publisher.publish(articleId, revisionOf(articleId)));
        unpublisher.unpublish(articleId, revisionOf(articleId));
        requiringNoJob(() -> unpublisher.unpublish(articleId, revisionOf(articleId)));

        requiringNoJob(() -> topicEditor.replace(
                topicId, new TopicUpdateInput("Java", null, false, null)));
        requiringNoJob(() -> conceptCreator.create(new ConceptCreateInput(
                "threading", "Threading", null, true,
                List.of(new ConceptExpressionInput("Thread", "en", true)))));
    }

    @Test
    void request_ShouldFail_WhenNoTransactionIsActive() {
        ProjectionTarget target = new ProjectionTarget(UUID.randomUUID(), 1);

        assertThatThrownBy(() -> projections.request(List.of(target)))
                .isInstanceOf(IllegalTransactionStateException.class);
        assertThat(jobCount()).isZero();
    }

    /** Runs a change and checks that it added jobs and that no current revision is without one. */
    private <T> T requiringJobs(Supplier<T> change) {
        long before = jobCount();
        T result = change.get();
        assertThat(jobCount()).isGreaterThan(before);
        assertEveryContentHasCurrentJob();
        return result;
    }

    private void requiringNoJob(Runnable action) {
        long before = jobCount();
        action.run();
        assertThat(jobCount()).isEqualTo(before);
    }

    private void assertEveryContentHasCurrentJob() {
        assertThat(jdbc.queryForList("""
                SELECT item.slug FROM content_item item
                 WHERE NOT EXISTS (
                           SELECT 1 FROM retrieval_projection_job job
                            WHERE job.content_id = item.id
                              AND job.target_revision = item.revision)
                """, String.class)).isEmpty();
    }

    private long jobCount() {
        return jdbc.queryForObject("SELECT count(*) FROM retrieval_projection_job", Long.class);
    }

    private long jobCountOf(UUID contentId) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM retrieval_projection_job WHERE content_id = ?",
                Long.class, contentId);
    }

    private long revisionOf(UUID contentId) {
        return jdbc.queryForObject(
                "SELECT revision FROM content_item WHERE id = ?", Long.class, contentId);
    }

    private static ContentRecordInput common(String slug, UUID... topicIds) {
        return new ContentRecordInput("Title " + slug, slug, "Summary", List.of(topicIds), vn.io.ajarline.content.contract.CoverSelection.keep());
    }

    private static ArticleContentInput article(String slug, String body, UUID... topicIds) {
        return new ArticleContentInput(
                "Title " + slug, slug, "Summary", body, List.of(topicIds));
    }

    private static ArticleContentInput articleIn(String slug, UUID moduleId, int position) {
        return new ArticleContentInput(
                "Title " + slug, slug, "Summary", "# Body", List.of(),
                new ArticlePlacement(moduleId, position));
    }

    private static NewsContentInput news(String slug, String body, UUID... topicIds) {
        return new NewsContentInput(common(slug, topicIds), body,
                new NewsSource("A source", "https://example.com/story", null));
    }

    private static SeriesContentInput series(String overview) {
        return new SeriesContentInput(common("a-series"), overview);
    }

    private static ModuleContentInput module(String slug, UUID seriesId, int position) {
        return new ModuleContentInput(common(slug), "# Overview", seriesId, position);
    }
}
