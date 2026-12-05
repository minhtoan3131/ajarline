package vn.io.ajarline.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaOperationException;
import vn.io.ajarline.media.contract.MediaReader;
import vn.io.ajarline.media.contract.MediaRemover;
import vn.io.ajarline.media.contract.MediaUsage;
import vn.io.ajarline.media.contract.MediaUsageKind;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.NewsTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, MediaStorageTestConfiguration.class})
class ContentCoverUsageSourceIT {

    private static final UUID FIRST = UUID.fromString("00000000-0000-0000-0000-00000000b001");
    private static final UUID SECOND = UUID.fromString("00000000-0000-0000-0000-00000000b002");

    @Autowired private MediaReader reader;
    @Autowired private MediaRemover remover;
    @Autowired private JdbcTemplate jdbc;

    private UUID imageId;

    @BeforeEach
    void insertAnImageAndTwoNewsItems() {
        cleanUp();
        imageId = MediaAssetRows.insert(
                jdbc, MediaAssetRows.sha('a'), "OWN", Instant.parse("2026-12-01T00:00:00Z"), null, null, null);
        NewsTestData.insertCompleteDraft(jdbc, FIRST, "first-news");
        NewsTestData.insertCompleteDraft(jdbc, SECOND, "second-news");
        jdbc.update("UPDATE content_item SET status = 'UNPUBLISHED' WHERE id = ?", SECOND);
        jdbc.update("UPDATE content_item SET cover_media_id = ? WHERE id IN (?, ?)", imageId, FIRST, SECOND);
    }

    @AfterEach
    void cleanUp() {
        LearningTestData.deleteAll(jdbc);
        jdbc.update("DELETE FROM media_deletion");
        jdbc.update("DELETE FROM media_asset");
    }

    @Test
    void usages_ShouldListEveryItemThatUsesTheImage_WhenItemsAreInAnyStatus() {
        assertThat(reader.get(imageId).usages())
                .extracting(MediaUsage::kind, MediaUsage::contentId)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(MediaUsageKind.COVER, FIRST),
                        org.assertj.core.groups.Tuple.tuple(MediaUsageKind.COVER, SECOND));
        assertThat(reader.get(imageId).usages()).allSatisfy(usage -> {
            assertThat(usage.topicId()).isNull();
            assertThat(usage.title()).isNotBlank();
        });
    }

    @Test
    void delete_ShouldBeRefusedThenAllowed_WhenTheCoverIsRemoved() {
        assertThatThrownBy(() -> remover.delete(imageId)).isInstanceOfSatisfying(
                MediaOperationException.class,
                failure -> assertThat(failure.code()).isEqualTo(MediaFailureCode.MEDIA_IN_USE));

        jdbc.update("UPDATE content_item SET cover_media_id = NULL");
        remover.delete(imageId);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM media_asset", Long.class)).isZero();
    }

    @Test
    void delete_ShouldKeepTheImage_WhenTheItemThatUsesItIsDeleted() {
        jdbc.update("DELETE FROM content_item WHERE id = ?", FIRST);

        assertThat(reader.get(imageId).usages()).extracting(MediaUsage::contentId).containsExactly(SECOND);
    }
}
