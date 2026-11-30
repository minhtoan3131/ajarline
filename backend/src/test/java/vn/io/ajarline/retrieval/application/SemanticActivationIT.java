package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.content.contract.PublicationStatus;
import vn.io.ajarline.retrieval.infrastructure.postgres.ClaimedProjectionJob;
import vn.io.ajarline.retrieval.projection.LexicalDocumentBuilder;
import vn.io.ajarline.retrieval.projection.MarkdownStructureParser;
import vn.io.ajarline.retrieval.query.TechnicalExpressionExtractor;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.ContentTestData;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MutableClock;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.ProjectionTestData;
import vn.io.ajarline.support.TopicTestData;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static vn.io.ajarline.support.PassageTestData.MODEL;
import static vn.io.ajarline.support.PassageTestData.passage;
import static vn.io.ajarline.support.PassageTestData.unitEmbedding;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class})
class SemanticActivationIT {

    private static final Instant NOW = Instant.parse("2026-11-30T00:00:00Z");
    private static final Instant LEXICAL_TIME = Instant.parse("2026-11-29T00:00:00Z");
    private static final UUID ARTICLE_ID = TopicTestData.uuid(5201);

    @Autowired private ProjectionInputService inputs;
    @Autowired private LexicalActivationService lexicalActivation;
    @Autowired private SemanticActivationService activation;
    @Autowired private MutableClock clock;
    @Autowired private JdbcTemplate jdbc;

    private final MarkdownStructureParser parser = new MarkdownStructureParser();
    private final LexicalDocumentBuilder builder =
            new LexicalDocumentBuilder(new TechnicalExpressionExtractor());

    @BeforeEach
    void insertArticleWithSearchData() {
        deleteRows();
        clock.set(NOW);
        ContentTestData.insertArticle(
                jdbc, ARTICLE_ID, "an-article", "A title", PublicationStatus.DRAFT);
        activateLexical(1);
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    void activate_ShouldSavePassagesAndCompleteJob_WhenRevisionIsCurrent() {
        ClaimedProjectionJob job = runningJob(1);
        jdbc.update("UPDATE retrieval_projection_job SET lexical_activated_at = ? WHERE id = ?",
                LEXICAL_TIME.atOffset(ZoneOffset.UTC), job.id());

        boolean saved = activate(job, "First", "Second");

        assertThat(saved).isTrue();
        assertThat(passages()).containsExactly("1:First", "1:Second");
        assertThat(semanticState()).isEqualTo("READY");
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM retrieval_entity WHERE semantic_ready_at = ?
                """, Long.class, NOW.atOffset(ZoneOffset.UTC))).isEqualTo(1);
        assertThat(stateOf(job)).isEqualTo("COMPLETED");
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM retrieval_projection_job
                 WHERE id = ? AND semantic_completed_at = ? AND finished_at = ?
                   AND lexical_activated_at = ?
                """, Long.class, job.id(), NOW.atOffset(ZoneOffset.UTC),
                NOW.atOffset(ZoneOffset.UTC), LEXICAL_TIME.atOffset(ZoneOffset.UTC)))
                .isEqualTo(1);
    }

    @Test
    void activate_ShouldReplaceAllPassages_WhenNewerRevisionIsActivated() {
        activate(runningJob(1), "Old one", "Old two");
        raiseRevision();
        activateLexical(2);

        activate(runningJob(2), "New");

        assertThat(passages()).containsExactly("2:New");
        assertThat(semanticState()).isEqualTo("READY");
    }

    @Test
    void activate_ShouldKeepPassagesAndCancelJob_WhenTargetRevisionIsOld() {
        activate(runningJob(1), "Old");
        ClaimedProjectionJob job = runningJob(1);
        raiseRevision();

        boolean saved = activate(job, "Late");

        assertThat(saved).isFalse();
        assertThat(passages()).containsExactly("1:Old");
        assertThat(stateOf(job)).isEqualTo("CANCELLED_STALE");
    }

    @Test
    void activate_ShouldFailJob_WhenTargetRevisionIsAhead() {
        ClaimedProjectionJob job = runningJob(5);

        boolean saved = activate(job, "Text");

        assertThat(saved).isFalse();
        assertThat(passages()).isEmpty();
        assertThat(stateOf(job)).isEqualTo("FAILED");
        assertThat(errorCodeOf(job)).isEqualTo("REVISION_INTEGRITY");
    }

    @Test
    void activate_ShouldFailJob_WhenSearchDataHasAnOlderRevision() {
        activate(runningJob(1), "Old");
        raiseRevision();
        ClaimedProjectionJob job = runningJob(2);

        boolean saved = activate(job, "New");

        assertThat(saved).isFalse();
        assertThat(passages()).containsExactly("1:Old");
        assertThat(stateOf(job)).isEqualTo("FAILED");
        assertThat(errorCodeOf(job)).isEqualTo("REVISION_INTEGRITY");
    }

    @Test
    void activate_ShouldFailJob_WhenSearchDataIsMissing() {
        jdbc.update("DELETE FROM retrieval_entity WHERE content_id = ?", ARTICLE_ID);
        ClaimedProjectionJob job = runningJob(1);

        boolean saved = activate(job, "Text");

        assertThat(saved).isFalse();
        assertThat(stateOf(job)).isEqualTo("FAILED");
        assertThat(errorCodeOf(job)).isEqualTo("REVISION_INTEGRITY");
    }

    @Test
    void activate_ShouldSaveNothing_WhenContentWasDeleted() {
        ClaimedProjectionJob job = runningJob(1);
        jdbc.update("DELETE FROM content_item WHERE id = ?", ARTICLE_ID);

        boolean saved = activate(job, "Text");

        assertThat(saved).isFalse();
        assertThat(passages()).isEmpty();
    }

    @Test
    void activate_ShouldKeepPreviousData_WhenSavingPassagesFails() {
        activate(runningJob(1), "Old");
        raiseRevision();
        activateLexical(2);
        ClaimedProjectionJob job = runningJob(2);

        // The same ordinal twice breaks the unique constraint after the old rows are removed.
        assertThatThrownBy(() -> activation.activate(job, MODEL,
                List.of(passage(0, "New"), passage(0, "Again")),
                List.of(unitEmbedding(0), unitEmbedding(1))))
                .isInstanceOf(DataAccessException.class);

        assertThat(passages()).containsExactly("1:Old");
        assertThat(semanticState()).isEqualTo("PENDING");
        assertThat(stateOf(job)).isEqualTo("RUNNING");
    }

    @Test
    void activate_ShouldKeepPreviousData_WhenJobIsNoLongerRunning() {
        activate(runningJob(1), "Old");
        raiseRevision();
        activateLexical(2);
        ClaimedProjectionJob job = runningJob(2);
        jdbc.update("UPDATE retrieval_projection_job SET state = 'PENDING' WHERE id = ?",
                job.id());

        assertThatThrownBy(() -> activate(job, "New"))
                .isInstanceOf(IllegalStateException.class);

        assertThat(passages()).containsExactly("1:Old");
        assertThat(semanticState()).isEqualTo("PENDING");
        assertThat(stateOf(job)).isEqualTo("PENDING");
    }

    private void activateLexical(long revision) {
        ProjectionInput input = inputs.read(ARTICLE_ID).orElseThrow();
        lexicalActivation.activate(runningJob(revision),
                builder.build(input.source(), parser.parse(input.ownMarkdown())));
    }

    private boolean activate(ClaimedProjectionJob job, String first) {
        return activation.activate(job, MODEL,
                List.of(passage(0, first)), List.of(unitEmbedding(0)));
    }

    private boolean activate(ClaimedProjectionJob job, String first, String second) {
        return activation.activate(job, MODEL,
                List.of(passage(0, first), passage(1, second)),
                List.of(unitEmbedding(0), unitEmbedding(1)));
    }

    private ClaimedProjectionJob runningJob(long targetRevision) {
        return ProjectionTestData.insertRunningJob(jdbc, ARTICLE_ID, targetRevision);
    }

    private void raiseRevision() {
        jdbc.update("UPDATE content_item SET revision = revision + 1 WHERE id = ?", ARTICLE_ID);
    }

    private List<String> passages() {
        return jdbc.queryForList("""
                SELECT source_revision || ':' || passage_text
                  FROM retrieval_passage
                 ORDER BY ordinal
                """, String.class);
    }

    private String semanticState() {
        return jdbc.queryForObject(
                "SELECT semantic_state FROM retrieval_entity WHERE content_id = ?",
                String.class, ARTICLE_ID);
    }

    private String stateOf(ClaimedProjectionJob job) {
        return jdbc.queryForObject(
                "SELECT state FROM retrieval_projection_job WHERE id = ?",
                String.class, job.id());
    }

    private String errorCodeOf(ClaimedProjectionJob job) {
        return jdbc.queryForObject(
                "SELECT last_error_code FROM retrieval_projection_job WHERE id = ?",
                String.class, job.id());
    }
}
