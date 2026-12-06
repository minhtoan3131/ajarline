package vn.io.ajarline.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import vn.io.ajarline.content.contract.ArticleContentInput;
import vn.io.ajarline.content.contract.ArticleCreator;
import vn.io.ajarline.content.contract.ArticleEditor;
import vn.io.ajarline.content.contract.ContentImageException;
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
import vn.io.ajarline.media.contract.MediaLookup;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class,
        MediaStorageTestConfiguration.class})
class ContentBodyImagesIT {

    private static final Instant NOW = Instant.parse("2026-12-01T00:00:00Z");

    @Autowired private NewsCreator newsCreator;
    @Autowired private NewsEditor newsEditor;
    @Autowired private ArticleCreator articleCreator;
    @Autowired private ArticleEditor articleEditor;
    @Autowired private SeriesCreator seriesCreator;
    @Autowired private ModuleCreator moduleCreator;
    @Autowired private ModuleEditor moduleEditor;
    @Autowired private JdbcTemplate jdbc;
    @MockitoSpyBean private MediaLookup mediaLookup;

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
    void create_ShouldKeepOneUsagePerImage_WhenTheSameImageIsInsertedTwice() {
        String body = image("a", imageA) + "\n\n" + image("again", imageA) + "\n\n" + image("b", imageB);

        UUID id = newsCreator.create(news("a-news", "Title", body)).record().id();

        assertThat(usagesOf(id)).containsExactlyInAnyOrder(imageA, imageB);
    }

    @Test
    void replace_ShouldAddChangeAndRemoveUsages_WhenTheMarkdownChanges() {
        UUID id = newsCreator.create(news("a-news", "Title", "# Body")).record().id();
        assertThat(usagesOf(id)).isEmpty();

        newsEditor.replace(id, revisionOf(id), news("a-news", "Title", image("a", imageA)));
        assertThat(usagesOf(id)).containsExactly(imageA);

        newsEditor.replace(id, revisionOf(id),
                news("a-news", "Title", image("a", imageA) + "\n\n" + image("b", imageB)));
        assertThat(usagesOf(id)).containsExactlyInAnyOrder(imageA, imageB);

        newsEditor.replace(id, revisionOf(id), news("a-news", "Title", image("b", imageB)));
        assertThat(usagesOf(id)).containsExactly(imageB);

        newsEditor.replace(id, revisionOf(id), news("a-news", "Title", "No image now"));
        assertThat(usagesOf(id)).isEmpty();
    }

    @Test
    void replace_ShouldNotAskTheLibraryOrTouchUsages_WhenOnlyTheTitleChanges() {
        UUID id = newsCreator.create(news("a-news", "Title", image("a", imageA))).record().id();
        clearInvocations(mediaLookup);

        var saved = newsEditor.replace(id, 1, news("a-news", "New title", image("a", imageA)));

        assertThat(saved.record().revision()).isEqualTo(2);
        assertThat(usagesOf(id)).containsExactly(imageA);
        verify(mediaLookup, never()).refsOf(anyCollection());
    }

    @Test
    void replace_ShouldStillSaveTheTitle_WhenAnOldTextHasAnOutsideImage() {
        UUID id = newsCreator.create(news("a-news", "Title", "# Body")).record().id();
        String oldBody = "![old](https://example.com/old.png)";
        jdbc.update("UPDATE news SET body_markdown = ? WHERE content_id = ?", oldBody, id);

        var saved = newsEditor.replace(id, 1, news("a-news", "New title", oldBody));

        assertThat(saved.record().title()).isEqualTo("New title");
        assertThat(usagesOf(id)).isEmpty();
    }

    @Test
    void replace_ShouldKeepEverythingAsItWas_WhenAnImageIsNotInTheLibrary() {
        UUID id = newsCreator.create(news("a-news", "Title", image("a", imageA))).record().id();

        assertThatThrownBy(() -> newsEditor.replace(
                id, 1, news("a-news", "New title", image("a", UUID.randomUUID()))))
                .isInstanceOf(ContentImageException.class);

        assertThat(revisionOf(id)).isEqualTo(1);
        assertThat(usagesOf(id)).containsExactly(imageA);
        assertThat(jdbc.queryForObject("SELECT title FROM content_item WHERE id = ?", String.class, id))
                .isEqualTo("Title");
    }

    @Test
    void replace_ShouldAddChangeAndRemoveUsages_WhenAnArticleMarkdownChanges() {
        UUID id = articleCreator.create(article("an-article", image("a", imageA))).id();
        assertThat(usagesOf(id)).containsExactly(imageA);

        articleEditor.replace(id, revisionOf(id), article("an-article", image("b", imageB)));
        assertThat(usagesOf(id)).containsExactly(imageB);

        articleEditor.replace(id, revisionOf(id), article("an-article", "No image now"));
        assertThat(usagesOf(id)).isEmpty();
    }

    @Test
    void replace_ShouldAddChangeAndRemoveUsages_WhenAModuleOverviewChanges() {
        UUID seriesId = seriesCreator.create(new SeriesContentInput(
                new ContentRecordInput("A series", "a-series", "Summary", List.of(), CoverSelection.keep()),
                "# Overview")).record().id();
        UUID id = moduleCreator.create(module(seriesId, image("a", imageA))).record().id();
        assertThat(usagesOf(id)).containsExactly(imageA);

        moduleEditor.replace(id, revisionOf(id), module(seriesId, image("b", imageB)));
        assertThat(usagesOf(id)).containsExactly(imageB);

        moduleEditor.replace(id, revisionOf(id), module(seriesId, "No image now"));
        assertThat(usagesOf(id)).isEmpty();
    }

    private static ArticleContentInput article(String slug, String body) {
        return new ArticleContentInput("Title " + slug, slug, "Summary", body);
    }

    private static ModuleContentInput module(UUID seriesId, String overview) {
        return new ModuleContentInput(
                new ContentRecordInput("A module", "a-module", "Summary", List.of(), CoverSelection.keep()),
                overview, seriesId, 1);
    }

    private Set<UUID> usagesOf(UUID contentId) {
        return Set.copyOf(jdbc.queryForList(
                "SELECT media_id FROM media_usage WHERE content_id = ?", UUID.class, contentId));
    }

    private long revisionOf(UUID id) {
        return jdbc.queryForObject("SELECT revision FROM content_item WHERE id = ?", Long.class, id);
    }

    private static String image(String alt, UUID id) {
        return "![" + alt + "](media:" + id + ")";
    }

    private static NewsContentInput news(String slug, String title, String body) {
        return new NewsContentInput(
                new ContentRecordInput(title, slug, "Summary", List.of(), CoverSelection.keep()),
                body,
                new NewsSource("A source", "https://example.com/story", null));
    }
}
