package vn.io.ajarline.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Map;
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
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaOperationException;
import vn.io.ajarline.media.contract.MediaReader;
import vn.io.ajarline.media.contract.MediaRemover;
import vn.io.ajarline.media.contract.MediaUsage;
import vn.io.ajarline.media.contract.MediaUsageKind;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class,
        MediaStorageTestConfiguration.class})
class ContentBodyUsageSourceIT {

    @Autowired private ArticleCreator articleCreator;
    @Autowired private ArticleEditor articleEditor;
    @Autowired private MediaReader reader;
    @Autowired private MediaRemover remover;
    @Autowired private ContentBodyUsageSource source;
    @Autowired private JdbcTemplate jdbc;

    private UUID imageId;
    private UUID otherImageId;

    @BeforeEach
    void insertTwoImages() {
        cleanUp();
        Instant now = Instant.parse("2026-12-01T00:00:00Z");
        imageId = MediaAssetRows.insert(jdbc, MediaAssetRows.sha('a'), "OWN", now, null, null, null);
        otherImageId = MediaAssetRows.insert(jdbc, MediaAssetRows.sha('b'), "OWN", now, null, null, null);
    }

    @AfterEach
    void cleanUp() {
        LearningTestData.deleteAll(jdbc);
        jdbc.update("DELETE FROM media_deletion");
        jdbc.update("DELETE FROM media_asset");
    }

    @Test
    void usages_ShouldListTheContentWithItsTitle_WhenAnArticleHasTheImage() {
        UUID id = articleCreator.create(article("first", imageId)).id();
        UUID second = articleCreator.create(article("second", imageId)).id();
        jdbc.update("UPDATE content_item SET status = 'UNPUBLISHED' WHERE id = ?", second);

        assertThat(reader.get(imageId).usages())
                .extracting(MediaUsage::kind, MediaUsage::contentId, MediaUsage::title)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(MediaUsageKind.BODY, id, "Title first"),
                        org.assertj.core.groups.Tuple.tuple(MediaUsageKind.BODY, second, "Title second"));
    }

    @Test
    void usagesOf_ShouldAnswerForManyImagesAtOnce_WhenImagesAreInDifferentContent() {
        UUID first = articleCreator.create(article("first", imageId)).id();
        UUID second = articleCreator.create(article("second", otherImageId)).id();

        Map<UUID, List<MediaUsage>> usages = source.usagesOf(List.of(imageId, otherImageId));

        assertThat(usages.get(imageId)).extracting(MediaUsage::contentId).containsExactly(first);
        assertThat(usages.get(otherImageId)).extracting(MediaUsage::contentId).containsExactly(second);
        assertThat(source.usagesOf(List.of())).isEmpty();
    }

    @Test
    void delete_ShouldBeRefusedThenAllowed_WhenTheImageIsRemovedFromTheText() {
        UUID id = articleCreator.create(article("first", imageId)).id();

        assertThatThrownBy(() -> remover.delete(imageId)).isInstanceOfSatisfying(
                MediaOperationException.class,
                failure -> assertThat(failure.code()).isEqualTo(MediaFailureCode.MEDIA_IN_USE));

        articleEditor.replace(id, 1, new ArticleContentInput("Title first", "first", "Summary", "No image"));
        remover.delete(imageId);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM media_asset WHERE id = ?", Long.class, imageId))
                .isZero();
    }

    @Test
    void delete_ShouldKeepTheImage_WhenTheDraftThatUsesItIsDeleted() {
        UUID id = articleCreator.create(article("first", imageId)).id();
        jdbc.update("DELETE FROM content_item WHERE id = ?", id);

        assertThat(reader.get(imageId).usages()).isEmpty();
    }

    private static ArticleContentInput article(String slug, UUID image) {
        return new ArticleContentInput(
                "Title " + slug, slug, "Summary", "![alt](media:" + image + ")");
    }
}
