package vn.io.ajarline.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static vn.io.ajarline.support.TopicTestData.uuid;

import java.time.Instant;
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
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.PublicContentSummary;
import vn.io.ajarline.content.contract.PublicationStatus;
import vn.io.ajarline.media.contract.MediaLookup;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.ContentTestData;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.NewsTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class,
        MediaStorageTestConfiguration.class})
class PublicContentCoverLookupIT {

    @Autowired private PublicContentService service;
    @Autowired private JdbcTemplate jdbc;

    @MockitoSpyBean private MediaLookup mediaLookup;

    private UUID imageA;
    private UUID imageB;

    @BeforeEach
    void insertImagesAndThreeNewsItems() {
        cleanUp();
        imageA = MediaAssetRows.insert(jdbc, MediaAssetRows.sha('a'), "OWN", Instant.now(), null, null, null);
        imageB = MediaAssetRows.insert(jdbc, MediaAssetRows.sha('b'), "OWN", Instant.now(), null, null, null);
        insertPublishedNews(1, imageA);
        insertPublishedNews(2, imageB);
        insertPublishedNews(3, null);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM content_item");
        jdbc.update("DELETE FROM media_deletion");
        jdbc.update("DELETE FROM media_asset");
    }

    @Test
    void findPublicNews_ShouldAskTheLibraryOnceForThePage_WhenManyItemsHaveCovers() {
        PublicNewsPage page = service.findPublicNews(0, 10);

        verify(mediaLookup, times(1)).refsOf(any());
        assertThat(page.entries()).hasSize(3);
        assertThat(page.entries()).filteredOn(entry -> entry.content().cover() != null).hasSize(2);
        assertThat(page.entries().stream().map(entry -> entry.content().cover())
                .filter(cover -> cover != null).map(cover -> cover.id()))
                .containsExactlyInAnyOrder(imageA, imageB);
    }

    @Test
    void findPublicNews_ShouldFailTheWholeRead_WhenTheLibraryFails() {
        doThrow(new IllegalStateException("The library failed.")).when(mediaLookup).refsOf(any());

        assertThatThrownBy(() -> service.findPublicNews(0, 10)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void findPublicSummaries_ShouldGiveNoCover_WhenAnArticleHasACoverColumn() {
        UUID articleId = uuid(50);
        ContentTestData.insertArticle(jdbc, articleId, "an-article", "An article", PublicationStatus.PUBLISHED);
        jdbc.update("UPDATE content_item SET cover_media_id = ? WHERE id = ?", imageA, articleId);

        PublicContentSummary summary = service
                .findPublicSummaries(Set.of(articleId), Set.of(ContentType.ARTICLE)).get(articleId);

        assertThat(summary.cover()).isNull();
    }

    private void insertPublishedNews(int number, UUID coverId) {
        UUID id = uuid(number);
        NewsTestData.insertNews(jdbc, id, "news-" + number, PublicationStatus.PUBLISHED,
                "A summary", "# A body", "A source", "https://example.com/story");
        jdbc.update("UPDATE content_item SET cover_media_id = ? WHERE id = ?", coverId, id);
    }
}
