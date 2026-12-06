package vn.io.ajarline.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;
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
import vn.io.ajarline.content.contract.ContentRecordReader;
import vn.io.ajarline.media.contract.MediaLookup;
import vn.io.ajarline.media.contract.MediaRef;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class,
        MediaStorageTestConfiguration.class})
class ContentRecordMediaIT {

    @Autowired private ContentRecordReader reader;
    @Autowired private ArticleCreator articleCreator;
    @Autowired private JdbcTemplate jdbc;
    @MockitoSpyBean private MediaLookup mediaLookup;

    private UUID imageA;
    private UUID imageB;

    @BeforeEach
    void insertTwoImages() {
        cleanUp();
        Instant now = Instant.parse("2026-12-01T00:00:00Z");
        imageA = MediaAssetRows.insert(jdbc, MediaAssetRows.sha('a'), "OWN", now, null, null, null);
        imageB = MediaAssetRows.insert(jdbc, MediaAssetRows.sha('b'), "OWN", now, null, null, null);
    }

    @AfterEach
    void cleanUp() {
        LearningTestData.deleteAll(jdbc);
        jdbc.update("DELETE FROM media_deletion");
        jdbc.update("DELETE FROM media_asset");
    }

    @Test
    void mediaOf_ShouldGiveEveryImageOfTheText_WhenTheTextHasImages() {
        UUID id = articleCreator.create(article(
                "![a](media:" + imageA + ")\n\n![b](media:" + imageB + ")\n\n![again](media:" + imageA + ")")).id();
        clearInvocations(mediaLookup);

        Map<UUID, MediaRef> media = reader.mediaOf(id);

        assertThat(media).containsOnlyKeys(imageA, imageB);
        assertThat(media.get(imageA).id()).isEqualTo(imageA);
        verify(mediaLookup, times(1)).refsOf(argThat((Collection<UUID> ids) -> ids.contains(imageA)));
    }

    @Test
    void mediaOf_ShouldBeEmptyAndSkipTheLibrary_WhenTheTextHasNoLibraryImage() {
        UUID id = articleCreator.create(article("# Only text")).id();
        clearInvocations(mediaLookup);

        assertThat(reader.mediaOf(id)).isEmpty();
        verify(mediaLookup, never()).refsOf(anyCollection());
    }

    @Test
    void mediaOf_ShouldBeEmpty_WhenTheItemIsUnknown() {
        assertThat(reader.mediaOf(UUID.randomUUID())).isEmpty();
    }

    private static ArticleContentInput article(String body) {
        return new ArticleContentInput("An Article", "an-article", "Summary", body);
    }
}
