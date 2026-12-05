package vn.io.ajarline.learning.application;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.io.ajarline.support.TopicTestData.uuid;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import vn.io.ajarline.content.contract.ArticleContentInput;
import vn.io.ajarline.content.contract.ArticleEditor;
import vn.io.ajarline.content.contract.ArticlePlacement;
import vn.io.ajarline.content.contract.ContentFailureCode;
import vn.io.ajarline.content.contract.ContentOperationException;
import vn.io.ajarline.content.contract.ContentRecordInput;
import vn.io.ajarline.content.contract.PublicationStatus;
import vn.io.ajarline.learning.contract.ModuleContentInput;
import vn.io.ajarline.learning.contract.ModuleEditor;
import vn.io.ajarline.learning.contract.ModuleRemover;
import vn.io.ajarline.support.ConcurrentActors;
import vn.io.ajarline.support.ConcurrentActors.Outcome;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlLockWait;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

/**
 * A writer reads the parent of a child before it locks that parent. Another writer can move
 * the child in between, so the first writer locks the old parent.
 *
 * <p>These tests show that the stale lock does no harm: every move raises the revision of the
 * child, and the child is locked and compared after its parent. The first writer then fails
 * with {@code REVISION_CONFLICT} before it writes anything.</p>
 */
@SpringBootTest
@Import({
        PostgreSqlTestConfiguration.class,
        ContentApplicationTestConfiguration.class
})
class StaleParentLockConcurrencyIT {

    private static final UUID SERIES = uuid(1);
    private static final UUID OTHER_SERIES = uuid(2);
    private static final UUID MODULE = uuid(11);
    private static final UUID SIBLING_MODULE = uuid(12);
    private static final UUID OTHER_MODULE = uuid(13);
    private static final UUID ARTICLE = uuid(21);
    private static final UUID SIBLING_ARTICLE = uuid(22);

    @Autowired
    private ModuleEditor moduleEditor;

    @Autowired
    private ModuleRemover moduleRemover;

    @Autowired
    private ArticleEditor articleEditor;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void insertHierarchy() {
        LearningTestData.deleteAll(jdbcTemplate);
        LearningTestData.insertSeries(jdbcTemplate, SERIES, "series");
        LearningTestData.insertSeries(jdbcTemplate, OTHER_SERIES, "other-series");
        LearningTestData.insertModule(jdbcTemplate, MODULE, "module", SERIES, 1);
        LearningTestData.insertModule(jdbcTemplate, SIBLING_MODULE, "sibling-module", SERIES, 2);
        LearningTestData.insertModule(jdbcTemplate, OTHER_MODULE, "other-module", OTHER_SERIES, 1);
        LearningTestData.insertArticleIn(
                jdbcTemplate, ARTICLE, "article", PublicationStatus.DRAFT, MODULE, 1);
        LearningTestData.insertArticleIn(
                jdbcTemplate, SIBLING_ARTICLE, "sibling-article", PublicationStatus.DRAFT, MODULE, 2);
    }

    @AfterEach
    void removeRows() {
        LearningTestData.deleteAll(jdbcTemplate);
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void replaceModule_ShouldFailWithRevisionConflict_WhenTheModuleMovedBeforeItsSeriesWasLocked()
            throws Exception {
        Outcome late = runWhileMoveOfModuleIsOpen(() -> moduleEditor.replace(
                MODULE, 1, moduleInput("Edited title", SERIES, 1)));

        assertRevisionConflict(late);
        assertModuleMovedOnly();
        assertThat(titleOf(MODULE)).isEqualTo("Moved title");
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void deleteModule_ShouldFailWithRevisionConflict_WhenTheModuleMovedBeforeItsSeriesWasLocked()
            throws Exception {
        // The Module must have no Article, or the delete would stop for another reason.
        jdbcTemplate.update("DELETE FROM module_article WHERE module_id = ?", MODULE);

        Outcome late = runWhileMoveOfModuleIsOpen(() -> {
            moduleRemover.delete(MODULE, 1);
            return null;
        });

        assertRevisionConflict(late);
        assertModuleMovedOnly();
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void replaceArticle_ShouldFailWithRevisionConflict_WhenTheArticleMovedBeforeItsModuleWasLocked()
            throws Exception {
        Outcome late = runWhileOpen(
                () -> articleEditor.replace(ARTICLE, 1,
                        articleInput("Moved title", new ArticlePlacement(OTHER_MODULE, 1))),
                () -> articleEditor.replace(ARTICLE, 1,
                        articleInput("Edited title", new ArticlePlacement(MODULE, 1))));

        assertRevisionConflict(late);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT module_id FROM module_article WHERE article_id = ?", UUID.class, ARTICLE))
                .isEqualTo(OTHER_MODULE);
        assertThat(childrenOf("module_article", "article_id", "module_id", MODULE))
                .containsExactly(Map.of("article_id", SIBLING_ARTICLE, "position", 1));
        assertThat(titleOf(ARTICLE)).isEqualTo("Moved title");
    }

    /**
     * Moves the Module to the other Series and keeps that transaction open while the late writer
     * starts.
     */
    private Outcome runWhileMoveOfModuleIsOpen(java.util.function.Supplier<Object> lateWork)
            throws Exception {
        return runWhileOpen(
                () -> moduleEditor.replace(MODULE, 1, moduleInput("Moved title", OTHER_SERIES, 2)),
                lateWork);
    }

    /**
     * Runs the move and holds its transaction open. The late writer starts, reads the old parent,
     * and must then wait for the lock of that parent. Only then does the move commit.
     *
     * @return the outcome of the late writer; the move must succeed
     */
    private Outcome runWhileOpen(java.util.function.Supplier<Object> move,
                                 java.util.function.Supplier<Object> lateWork) throws Exception {
        CountDownLatch moved = new CountDownLatch(1);
        CountDownLatch releaseMove = new CountDownLatch(1);
        AtomicInteger latePid = new AtomicInteger(-1);
        CountDownLatch lateStarted = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        Future<Outcome> mover = null;
        Future<Outcome> late = null;

        try {
            mover = executor.submit(() -> ConcurrentActors.inTransaction(transactionManager, () -> {
                Object result = move.get();
                moved.countDown();
                ConcurrentActors.awaitLatch(releaseMove, 10, "The move was not released.");
                return result;
            }));
            ConcurrentActors.awaitSignal(moved, mover, "The move did not finish its writes.");

            late = executor.submit(() -> ConcurrentActors.inTransaction(transactionManager, () -> {
                latePid.set(PostgreSqlLockWait.backendPid(jdbcTemplate));
                lateStarted.countDown();
                return lateWork.get();
            }));
            ConcurrentActors.awaitSignal(lateStarted, late, "The late writer did not start.");
            // The late writer has read the committed, old parent and now waits for its lock.
            PostgreSqlLockWait.await(jdbcTemplate, latePid.get());
            releaseMove.countDown();

            Outcome moveOutcome = mover.get(15, TimeUnit.SECONDS);
            assertThat(moveOutcome.failure()).isNull();
            return late.get(15, TimeUnit.SECONDS);
        } finally {
            releaseMove.countDown();
            ConcurrentActors.stop(executor, mover, late);
        }
    }

    private void assertModuleMovedOnly() {
        assertThat(jdbcTemplate.queryForObject(
                "SELECT series_id FROM module WHERE content_id = ?", UUID.class, MODULE))
                .isEqualTo(OTHER_SERIES);
        assertThat(childrenOf("module", "content_id", "series_id", SERIES))
                .containsExactly(Map.of("content_id", SIBLING_MODULE, "position", 1));
        assertThat(childrenOf("module", "content_id", "series_id", OTHER_SERIES))
                .containsExactly(
                        Map.of("content_id", OTHER_MODULE, "position", 1),
                        Map.of("content_id", MODULE, "position", 2));
    }

    private static void assertRevisionConflict(Outcome outcome) {
        assertThat(outcome.failure()).isInstanceOfSatisfying(ContentOperationException.class,
                failure -> assertThat(failure.code()).isEqualTo(ContentFailureCode.REVISION_CONFLICT));
    }

    private List<Map<String, Object>> childrenOf(
            String table, String idColumn, String parentColumn, UUID parentId) {
        return jdbcTemplate.queryForList(
                "SELECT " + idColumn + ", position FROM " + table
                        + " WHERE " + parentColumn + " = ? ORDER BY position",
                parentId);
    }

    private String titleOf(UUID id) {
        return jdbcTemplate.queryForObject(
                "SELECT title FROM content_item WHERE id = ?", String.class, id);
    }

    private static ModuleContentInput moduleInput(String title, UUID seriesId, int position) {
        return new ModuleContentInput(
                new ContentRecordInput(title, "module", "Fixture summary", List.of(), vn.io.ajarline.content.contract.CoverSelection.keep()),
                "Fixture overview",
                seriesId,
                position);
    }

    private static ArticleContentInput articleInput(String title, ArticlePlacement placement) {
        return new ArticleContentInput(
                title, "article", null, "# Body", List.of(), placement);
    }
}
