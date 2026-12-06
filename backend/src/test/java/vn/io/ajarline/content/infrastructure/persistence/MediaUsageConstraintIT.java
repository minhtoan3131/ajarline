package vn.io.ajarline.content.infrastructure.persistence;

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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.NewsTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, MediaStorageTestConfiguration.class})
class MediaUsageConstraintIT {

    private static final UUID NEWS_ID = UUID.fromString("00000000-0000-0000-0000-00000000c001");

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
        jdbc.update("DELETE FROM media_deletion");
        jdbc.update("DELETE FROM media_asset");
    }

    @Test
    void insert_ShouldBeRejected_WhenTheImageDoesNotExist() {
        assertThatThrownBy(() -> insertUsage(UUID.randomUUID(), NEWS_ID))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_media_usage_media");
    }

    @Test
    void insert_ShouldBeRejected_WhenTheContentDoesNotExist() {
        assertThatThrownBy(() -> insertUsage(mediaId, UUID.randomUUID()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_media_usage_content");
    }

    @Test
    void insert_ShouldBeRejected_WhenTheSamePairIsInsertedTwice() {
        insertUsage(mediaId, NEWS_ID);

        assertThatThrownBy(() -> insertUsage(mediaId, NEWS_ID))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("pk_media_usage");
    }

    @Test
    void delete_ShouldBeRejected_WhenTheImageIsStillUsed() {
        insertUsage(mediaId, NEWS_ID);

        assertThatThrownBy(() -> jdbc.update("DELETE FROM media_asset WHERE id = ?", mediaId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_media_usage_media");
    }

    @Test
    void delete_ShouldRemoveTheRowsAndKeepTheImage_WhenTheContentIsDeleted() {
        insertUsage(mediaId, NEWS_ID);

        jdbc.update("DELETE FROM content_item WHERE id = ?", NEWS_ID);

        assertThat(count("media_usage")).isZero();
        assertThat(count("media_asset")).isEqualTo(1);
    }

    @Test
    void schema_ShouldHaveTheNamedConstraintsAndTheContentIndex() {
        List<String> constraints = jdbc.queryForList("""
                SELECT conname FROM pg_constraint
                 WHERE conrelid = 'media_usage'::regclass
                   AND contype IN ('p', 'f')
                """, String.class);
        List<String> indexes = jdbc.queryForList(
                "SELECT indexname FROM pg_indexes WHERE tablename = 'media_usage'", String.class);

        assertThat(constraints).containsExactlyInAnyOrder(
                "pk_media_usage", "fk_media_usage_media", "fk_media_usage_content");
        assertThat(indexes).containsExactlyInAnyOrder("pk_media_usage", "ix_media_usage_content");
    }

    private void insertUsage(UUID media, UUID content) {
        jdbc.update("INSERT INTO media_usage (media_id, content_id) VALUES (?, ?)", media, content);
    }

    private long count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class);
    }
}
