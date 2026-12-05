package vn.io.ajarline.content.infrastructure.persistence;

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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.NewsTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, MediaStorageTestConfiguration.class})
class MediaCoverConstraintIT {

    private static final UUID NEWS_ID = UUID.fromString("00000000-0000-0000-0000-00000000a001");

    @Autowired
    private JdbcTemplate jdbc;

    private UUID mediaId;

    @BeforeEach
    void insertOneNewsAndOneImage() {
        cleanUp();
        mediaId = MediaAssetRows.insert(
                jdbc, MediaAssetRows.sha('a'), "OWN", Instant.parse("2026-12-01T00:00:00Z"), null, null, null);
        NewsTestData.insertCompleteDraft(jdbc, NEWS_ID, "a-news-item");
    }

    @AfterEach
    void cleanUp() {
        LearningTestData.deleteAll(jdbc);
        jdbc.update("DELETE FROM topic");
        jdbc.update("DELETE FROM media_deletion");
        jdbc.update("DELETE FROM media_asset");
    }

    @Test
    void cover_ShouldBeNull_WhenRowExistedBeforeTheMigration() {
        assertThat(jdbc.queryForObject(
                "SELECT cover_media_id FROM content_item WHERE id = ?", UUID.class, NEWS_ID)).isNull();
    }

    @Test
    void update_ShouldBeRejected_WhenCoverPointsToAMissingImage() {
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE content_item SET cover_media_id = ? WHERE id = ?", UUID.randomUUID(), NEWS_ID))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_content_item_cover_media");
    }

    @Test
    void delete_ShouldBeRejected_WhenTheImageIsACover() {
        jdbc.update("UPDATE content_item SET cover_media_id = ? WHERE id = ?", mediaId, NEWS_ID);

        assertThatThrownBy(() -> jdbc.update("DELETE FROM media_asset WHERE id = ?", mediaId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_content_item_cover_media");
    }

    @Test
    void delete_ShouldBeRejected_WhenTheImageIsATopicPicture() {
        UUID topicId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO topic (id, slug, name, description, active, created_at, updated_at, picture_media_id)
                VALUES (?, 'a-topic', 'A topic', NULL, true, now(), now(), ?)
                """, topicId, mediaId);

        assertThatThrownBy(() -> jdbc.update("DELETE FROM media_asset WHERE id = ?", mediaId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_topic_picture_media");
    }

    @Test
    void foreignKeys_ShouldHaveAnIndex_WhenMigrationIsApplied() {
        assertThat(jdbc.queryForList("""
                SELECT indexname FROM pg_indexes
                 WHERE indexname IN ('ix_content_item_cover_media_id', 'ix_topic_picture_media_id')
                """, String.class)).hasSize(2);
    }
}
