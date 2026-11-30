package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.PublicationStatus;
import vn.io.ajarline.retrieval.infrastructure.postgres.ClaimedProjectionJob;
import vn.io.ajarline.retrieval.projection.EntityExpression;
import vn.io.ajarline.retrieval.projection.LexicalDocument;
import vn.io.ajarline.retrieval.projection.LexicalDocumentBuilder;
import vn.io.ajarline.retrieval.projection.MarkdownStructureParser;
import vn.io.ajarline.retrieval.query.ExpressionSourceKind;
import vn.io.ajarline.retrieval.query.TechnicalExpression;
import vn.io.ajarline.retrieval.query.TechnicalExpressionExtractor;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.ContentTestData;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MutableClock;
import vn.io.ajarline.support.NewsTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.ProjectionTestData;
import vn.io.ajarline.support.TopicTestData;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class})
class LexicalActivationIT {

    private static final Instant NOW = Instant.parse("2026-11-29T00:00:00Z");
    private static final UUID ARTICLE_ID = TopicTestData.uuid(5001);
    private static final UUID NEWS_ID = TopicTestData.uuid(5002);
    private static final UUID SERIES_ID = TopicTestData.uuid(5003);
    private static final UUID MODULE_ID = TopicTestData.uuid(5004);

    @Autowired private ProjectionInputService inputs;
    @Autowired private LexicalActivationService activation;
    @Autowired private MutableClock clock;
    @Autowired private JdbcTemplate jdbc;

    private final MarkdownStructureParser parser = new MarkdownStructureParser();
    private final LexicalDocumentBuilder builder =
            new LexicalDocumentBuilder(new TechnicalExpressionExtractor());

    @BeforeEach
    void resetDatabaseAndClock() {
        deleteRows();
        clock.set(NOW);
        ContentTestData.insertArticle(
                jdbc, ARTICLE_ID, "an-article", "Đọc dữ liệu", PublicationStatus.DRAFT);
        replaceBody("# Giao dịch\n\nDùng `@Transactional` cho service.");
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    void activate_ShouldSaveSearchDataAndKeepJobRunning_WhenRevisionIsCurrent() {
        ClaimedProjectionJob job = runningJob(ARTICLE_ID, 1);

        RevisionCheck check = activation.activate(job, documentOf(ARTICLE_ID));

        assertThat(check).isEqualTo(RevisionCheck.CURRENT);
        assertThat(entityOf(ARTICLE_ID))
                .containsEntry("result_type", "ARTICLE")
                .containsEntry("source_revision", 1L)
                .containsEntry("projection_version", 3)
                .containsEntry("title_snapshot", "Đọc dữ liệu")
                .containsEntry("semantic_state", "PENDING")
                .containsEntry("freshness_at", null);
        // The search words have no accents.
        assertThat(matches(ARTICLE_ID, "doc du lieu giao dich")).isTrue();
        assertThat(expressionKindsOf(ARTICLE_ID, "@Transactional")).contains("INLINE_CODE");
        assertThat(stateOf(job)).isEqualTo("RUNNING");
        OffsetDateTime now = NOW.atOffset(ZoneOffset.UTC);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM retrieval_projection_job
                 WHERE id = ? AND lexical_activated_at = ? AND finished_at IS NULL
                """, Long.class, job.id(), now)).isEqualTo(1);
    }

    @Test
    void activate_ShouldReplaceAllSearchData_WhenNewerRevisionIsActivated() {
        activation.activate(runningJob(ARTICLE_ID, 1), documentOf(ARTICLE_ID));
        replaceBody("Gọi `save()` một lần.");
        raiseRevision(ARTICLE_ID);

        activation.activate(runningJob(ARTICLE_ID, 2), documentOf(ARTICLE_ID));

        assertThat(entityOf(ARTICLE_ID)).containsEntry("source_revision", 2L);
        assertThat(matches(ARTICLE_ID, "giao dich")).isFalse();
        assertThat(expressionKindsOf(ARTICLE_ID, "@Transactional")).isEmpty();
        assertThat(expressionKindsOf(ARTICLE_ID, "save()")).contains("INLINE_CODE");
    }

    @Test
    void activate_ShouldKeepSameSearchData_WhenSameRevisionRunsAgain() {
        activation.activate(runningJob(ARTICLE_ID, 1), documentOf(ARTICLE_ID));
        long expressions = expressionCount(ARTICLE_ID);

        RevisionCheck check =
                activation.activate(runningJob(ARTICLE_ID, 1), documentOf(ARTICLE_ID));

        assertThat(check).isEqualTo(RevisionCheck.CURRENT);
        assertThat(entityCount()).isEqualTo(1);
        assertThat(expressionCount(ARTICLE_ID)).isEqualTo(expressions);
    }

    @Test
    void activate_ShouldKeepPreviousSearchData_WhenSavingExpressionsFails() {
        activation.activate(runningJob(ARTICLE_ID, 1), documentOf(ARTICLE_ID));
        long expressions = expressionCount(ARTICLE_ID);
        raiseRevision(ARTICLE_ID);
        ClaimedProjectionJob job = runningJob(ARTICLE_ID, 2);
        EntityExpression entry = new EntityExpression(
                TechnicalExpression.of("save()"), ExpressionSourceKind.BODY, 0);
        // The same expression twice breaks the unique constraint after the entity is written.
        LexicalDocument broken = new LexicalDocument(ContentType.ARTICLE,
                "New title", "", "New title", "", "", "", "", null, List.of(entry, entry));

        assertThatThrownBy(() -> activation.activate(job, broken))
                .isInstanceOf(DataAccessException.class);

        assertThat(entityOf(ARTICLE_ID))
                .containsEntry("source_revision", 1L)
                .containsEntry("title_snapshot", "Đọc dữ liệu");
        assertThat(expressionCount(ARTICLE_ID)).isEqualTo(expressions);
        assertThat(stateOf(job)).isEqualTo("RUNNING");
    }

    @Test
    void activate_ShouldSaveNothing_WhenJobIsNoLongerRunning() {
        ClaimedProjectionJob job = runningJob(ARTICLE_ID, 1);
        LexicalDocument document = documentOf(ARTICLE_ID);
        jdbc.update("UPDATE retrieval_projection_job SET state = 'PENDING' WHERE id = ?",
                job.id());

        assertThatThrownBy(() -> activation.activate(job, document))
                .isInstanceOf(IllegalStateException.class);

        assertThat(entityCount()).isZero();
        assertThat(stateOf(job)).isEqualTo("PENDING");
    }

    @Test
    void activate_ShouldCancelJob_WhenTargetRevisionIsOld() {
        ClaimedProjectionJob job = runningJob(ARTICLE_ID, 1);
        LexicalDocument document = documentOf(ARTICLE_ID);
        raiseRevision(ARTICLE_ID);

        RevisionCheck check = activation.activate(job, document);

        assertThat(check).isEqualTo(RevisionCheck.STALE);
        assertThat(entityCount()).isZero();
        assertThat(stateOf(job)).isEqualTo("CANCELLED_STALE");
    }

    @Test
    void activate_ShouldFailJob_WhenTargetRevisionIsAhead() {
        ClaimedProjectionJob job = runningJob(ARTICLE_ID, 5);

        RevisionCheck check = activation.activate(job, documentOf(ARTICLE_ID));

        assertThat(check).isEqualTo(RevisionCheck.AHEAD);
        assertThat(entityCount()).isZero();
        assertThat(stateOf(job)).isEqualTo("FAILED");
        assertThat(jdbc.queryForObject(
                "SELECT last_error_code FROM retrieval_projection_job WHERE id = ?",
                String.class, job.id())).isEqualTo("REVISION_INTEGRITY");
    }

    @Test
    void activate_ShouldSaveNothing_WhenContentWasDeleted() {
        ClaimedProjectionJob job = runningJob(ARTICLE_ID, 1);
        LexicalDocument document = documentOf(ARTICLE_ID);
        jdbc.update("DELETE FROM content_item WHERE id = ?", ARTICLE_ID);

        RevisionCheck check = activation.activate(job, document);

        assertThat(check).isEqualTo(RevisionCheck.GONE);
        assertThat(inputs.read(ARTICLE_ID)).isEmpty();
        assertThat(entityCount()).isZero();
    }

    @Test
    void delete_ShouldRemoveSearchData_WhenContentHadSearchData() {
        activation.activate(runningJob(ARTICLE_ID, 1), documentOf(ARTICLE_ID));

        jdbc.update("DELETE FROM content_item WHERE id = ?", ARTICLE_ID);

        assertThat(entityCount()).isZero();
        assertThat(expressionCount(ARTICLE_ID)).isZero();
    }

    @Test
    void activate_ShouldKeepCodeNamesApart_WhenBodyHasCodeBlock() {
        replaceBody("""
                Bài viết.

                ```java
                OrderRepository repository = null;
                ```
                """);

        activation.activate(runningJob(ARTICLE_ID, 1), documentOf(ARTICLE_ID));

        assertThat(matches(ARTICLE_ID, "OrderRepository")).isFalse();
        assertThat(matchesCode(ARTICLE_ID, "OrderRepository")).isTrue();
        assertThat(entityOf(ARTICLE_ID))
                .containsEntry("lexical_text_code", "OrderRepository");
    }

    @Test
    void activate_ShouldDropOldCodeNames_WhenNewerRevisionHasNoCodeBlock() {
        replaceBody("```java\nOrderRepository repository = null;\n```");
        activation.activate(runningJob(ARTICLE_ID, 1), documentOf(ARTICLE_ID));
        replaceBody("Bài viết.");
        raiseRevision(ARTICLE_ID);

        activation.activate(runningJob(ARTICLE_ID, 2), documentOf(ARTICLE_ID));

        assertThat(matchesCode(ARTICLE_ID, "OrderRepository")).isFalse();
        assertThat(entityOf(ARTICLE_ID)).containsEntry("lexical_text_code", "");
    }

    @Test
    void activate_ShouldMatchPartOfName_WhenBodyHasCompoundName() {
        replaceBody("Gọi Thread.sleep() ở đây.");

        activation.activate(runningJob(ARTICLE_ID, 1), documentOf(ARTICLE_ID));

        assertThat(matches(ARTICLE_ID, "sleep")).isTrue();
        assertThat(matches(ARTICLE_ID, "Thread.sleep")).isTrue();
    }

    @Test
    void activate_ShouldStoreFreshness_WhenContentIsNews() {
        NewsTestData.insertNews(jdbc, NEWS_ID, "a-news", PublicationStatus.PUBLISHED,
                "Fixture summary", "# Fixture body",
                "Fixture source", "https://example.com/story");

        activation.activate(runningJob(NEWS_ID, 1), documentOf(NEWS_ID));

        assertThat(jdbc.queryForObject("""
                SELECT search.freshness_at = item.published_at
                  FROM retrieval_entity search
                  JOIN content_item item ON item.id = search.content_id
                 WHERE search.content_id = ?
                """, Boolean.class, NEWS_ID)).isTrue();
    }

    @Test
    void read_ShouldUseOwnOverview_WhenContentIsSeries() {
        LearningTestData.insertSeries(
                jdbc, SERIES_ID, "a-series", PublicationStatus.DRAFT, "# Lộ trình");
        LearningTestData.insertModule(jdbc, MODULE_ID, "a-module", SERIES_ID, 1);

        ProjectionInput input = inputs.read(SERIES_ID).orElseThrow();
        activation.activate(runningJob(SERIES_ID, 1), documentOf(input));

        assertThat(input.currentRevision()).isEqualTo(1);
        assertThat(input.ownMarkdown()).isEqualTo("# Lộ trình");
        // The text of the child Module is not part of the Series.
        assertThat(entityOf(SERIES_ID))
                .containsEntry("lexical_text_a", "Fixture a-series")
                .containsEntry("lexical_text_b", "Lộ trình")
                .containsEntry("lexical_text_d", "");
    }

    private ClaimedProjectionJob runningJob(UUID contentId, long targetRevision) {
        return ProjectionTestData.insertRunningJob(jdbc, contentId, targetRevision);
    }

    private LexicalDocument documentOf(UUID contentId) {
        return documentOf(inputs.read(contentId).orElseThrow());
    }

    private LexicalDocument documentOf(ProjectionInput input) {
        return builder.build(input.source(), parser.parse(input.ownMarkdown()));
    }

    private void replaceBody(String markdown) {
        jdbc.update("UPDATE article SET body_markdown = ? WHERE content_id = ?",
                markdown, ARTICLE_ID);
    }

    private void raiseRevision(UUID contentId) {
        jdbc.update("UPDATE content_item SET revision = revision + 1 WHERE id = ?", contentId);
    }

    private Map<String, Object> entityOf(UUID contentId) {
        return jdbc.queryForMap(
                "SELECT * FROM retrieval_entity WHERE content_id = ?", contentId);
    }

    private boolean matches(UUID contentId, String words) {
        return jdbc.queryForObject("""
                SELECT search_vector @@ plainto_tsquery('simple', ?)
                  FROM retrieval_entity
                 WHERE content_id = ?
                """, Boolean.class, words, contentId);
    }

    private boolean matchesCode(UUID contentId, String words) {
        return jdbc.queryForObject("""
                SELECT code_vector @@ plainto_tsquery('simple', ?)
                  FROM retrieval_entity
                 WHERE content_id = ?
                """, Boolean.class, words, contentId);
    }

    private List<String> expressionKindsOf(UUID contentId, String expression) {
        return jdbc.queryForList("""
                SELECT source_kind FROM retrieval_technical_expression
                 WHERE content_id = ? AND expression = ?
                """, String.class, contentId, expression);
    }

    private long entityCount() {
        return jdbc.queryForObject("SELECT count(*) FROM retrieval_entity", Long.class);
    }

    private long expressionCount(UUID contentId) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM retrieval_technical_expression WHERE content_id = ?",
                Long.class, contentId);
    }

    private String stateOf(ClaimedProjectionJob job) {
        return jdbc.queryForObject(
                "SELECT state FROM retrieval_projection_job WHERE id = ?",
                String.class, job.id());
    }
}
