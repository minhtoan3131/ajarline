package vn.io.ajarline.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import vn.io.ajarline.content.contract.ContentOperationException;
import vn.io.ajarline.content.contract.ContentRecordInput;
import vn.io.ajarline.content.contract.CoverSelection;
import vn.io.ajarline.content.contract.NewsContentInput;
import vn.io.ajarline.content.contract.NewsCreator;
import vn.io.ajarline.content.contract.NewsEditor;
import vn.io.ajarline.content.contract.NewsRemover;
import vn.io.ajarline.content.contract.NewsSource;
import vn.io.ajarline.learning.contract.ModuleContentInput;
import vn.io.ajarline.learning.contract.ModuleCreator;
import vn.io.ajarline.learning.contract.ModuleEditor;
import vn.io.ajarline.learning.contract.SeriesContentInput;
import vn.io.ajarline.learning.contract.SeriesCreator;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class,
        MediaStorageTestConfiguration.class})
class ContentCoverIT {

    private static final Instant NOW = Instant.parse("2026-12-01T00:00:00Z");

    @Autowired private NewsCreator newsCreator;
    @Autowired private NewsEditor newsEditor;
    @Autowired private NewsRemover newsRemover;
    @Autowired private SeriesCreator seriesCreator;
    @Autowired private ModuleCreator moduleCreator;
    @Autowired private ModuleEditor moduleEditor;
    @Autowired private ArticleCreator articleCreator;
    @Autowired private ArticleEditor articleEditor;
    @Autowired private JdbcTemplate jdbc;

    private UUID imageA;
    private UUID imageB;

    @BeforeEach
    void insertTwoImages() {
        cleanUp();
        imageA = MediaAssetRows.insert(jdbc, MediaAssetRows.sha('a'), "OWN", NOW, null, null, null);
        imageB = MediaAssetRows.insert(jdbc, MediaAssetRows.sha('b'), "OWN", NOW, null, null, null);
    }

    @AfterEach
    void cleanUp() {
        LearningTestData.deleteAll(jdbc);
        jdbc.update("DELETE FROM media_deletion");
        jdbc.update("DELETE FROM media_asset");
    }

    @Test
    void create_ShouldStoreTheCover_WhenTheImageExists() {
        UUID id = newsCreator.create(news("a-news", "Title", CoverSelection.of(imageA))).record().id();

        assertThat(coverOf(id)).isEqualTo(imageA);
        assertThat(revisionOf(id)).isEqualTo(1);
    }

    @Test
    void create_ShouldWriteNothing_WhenTheImageDoesNotExist() {
        assertCoverNotFound(() -> newsCreator.create(news("a-news", "Title", CoverSelection.of(UUID.randomUUID()))));

        assertThat(count("content_item")).isZero();
    }

    @Test
    void replace_ShouldRaiseTheRevisionAndRequestAProjection_WhenOnlyTheCoverChanges() {
        UUID id = newsCreator.create(news("a-news", "Title", CoverSelection.of(null))).record().id();

        var saved = newsEditor.replace(id, 1, news("a-news", "Title", CoverSelection.of(imageA)));

        assertThat(saved.record().revision()).isEqualTo(2);
        assertThat(saved.record().coverMediaId()).isEqualTo(imageA);
        assertThat(jobCount(id, 2)).isEqualTo(1);
    }

    @Test
    void replace_ShouldChangeNothing_WhenTheSameCoverIsSentAgain() {
        UUID id = newsCreator.create(news("a-news", "Title", CoverSelection.of(imageA))).record().id();

        var saved = newsEditor.replace(id, 1, news("a-news", "Title", CoverSelection.of(imageA)));

        assertThat(saved.record().revision()).isEqualTo(1);
        assertThat(jobCount(id, 2)).isZero();
    }

    @Test
    void replace_ShouldRaiseTheRevisionOnce_WhenTextAndCoverChangeTogether() {
        UUID id = newsCreator.create(news("a-news", "Title", CoverSelection.of(imageA))).record().id();

        var saved = newsEditor.replace(id, 1, news("a-news", "New title", CoverSelection.of(imageB)));

        assertThat(saved.record().revision()).isEqualTo(2);
        assertThat(coverOf(id)).isEqualTo(imageB);
        assertThat(jobCount(id, 2)).isEqualTo(1);
    }

    @Test
    void replace_ShouldRemoveTheCover_WhenTheCoverIsSetToNull() {
        UUID id = newsCreator.create(news("a-news", "Title", CoverSelection.of(imageA))).record().id();

        newsEditor.replace(id, 1, news("a-news", "Title", CoverSelection.of(null)));

        assertThat(coverOf(id)).isNull();
        assertThat(revisionOf(id)).isEqualTo(2);
    }

    @Test
    void replace_ShouldWriteNothing_WhenTheImageDoesNotExist() {
        UUID id = newsCreator.create(news("a-news", "Title", CoverSelection.of(null))).record().id();

        assertCoverNotFound(() -> newsEditor.replace(
                id, 1, news("a-news", "New title", CoverSelection.of(UUID.randomUUID()))));

        assertThat(revisionOf(id)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT title FROM content_item WHERE id = ?", String.class, id))
                .isEqualTo("Title");
        assertThat(jobCount(id, 2)).isZero();
    }

    @Test
    void delete_ShouldRemoveTheDraftAndKeepTheImage_WhenTheDraftHasACover() {
        UUID id = newsCreator.create(news("a-news", "Title", CoverSelection.of(imageA))).record().id();

        newsRemover.delete(id, 1);

        assertThat(count("content_item")).isZero();
        assertThat(count("media_asset")).isEqualTo(2);
    }

    @Test
    void replace_ShouldKeepTheCover_WhenAModuleIsEdited() {
        UUID seriesId = seriesCreator.create(new SeriesContentInput(common("a-series", CoverSelection.keep()), "# Overview"))
                .record().id();
        UUID moduleId = moduleCreator.create(module("a-module", seriesId, "Module")).record().id();
        jdbc.update("UPDATE content_item SET cover_media_id = ? WHERE id = ?", imageA, moduleId);

        var saved = moduleEditor.replace(moduleId, 1, module("a-module", seriesId, "New title"));

        assertThat(saved.record().revision()).isEqualTo(2);
        assertThat(coverOf(moduleId)).isEqualTo(imageA);
    }

    @Test
    void replace_ShouldKeepTheCover_WhenAnArticleIsEdited() {
        UUID id = articleCreator.create(article("an-article", "Title")).id();
        jdbc.update("UPDATE content_item SET cover_media_id = ? WHERE id = ?", imageA, id);

        articleEditor.replace(id, 1, article("an-article", "New title"));

        assertThat(revisionOf(id)).isEqualTo(2);
        assertThat(coverOf(id)).isEqualTo(imageA);
    }

    private void assertCoverNotFound(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ContentOperationException.class,
                failure -> assertThat(failure.code()).isEqualTo(ContentFailureCode.COVER_MEDIA_NOT_FOUND));
    }

    private UUID coverOf(UUID id) {
        return jdbc.queryForObject("SELECT cover_media_id FROM content_item WHERE id = ?", UUID.class, id);
    }

    private long revisionOf(UUID id) {
        return jdbc.queryForObject("SELECT revision FROM content_item WHERE id = ?", Long.class, id);
    }

    private long count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class);
    }

    private long jobCount(UUID id, long revision) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM retrieval_projection_job WHERE content_id = ? AND target_revision = ?",
                Long.class, id, revision);
    }

    private static ContentRecordInput common(String slug, CoverSelection cover) {
        return new ContentRecordInput("Title " + slug, slug, "Summary", List.of(), cover);
    }

    private static NewsContentInput news(String slug, String title, CoverSelection cover) {
        return new NewsContentInput(
                new ContentRecordInput(title, slug, "Summary", List.of(), cover),
                "# Body",
                new NewsSource("A source", "https://example.com/story", null));
    }

    private static ModuleContentInput module(String slug, UUID seriesId, String title) {
        return new ModuleContentInput(
                new ContentRecordInput(title, slug, "Summary", List.of(), CoverSelection.keep()),
                "# Overview", seriesId, 1);
    }

    private static ArticleContentInput article(String slug, String title) {
        return new ArticleContentInput(title, slug, "Summary", "# Body", List.of());
    }
}
