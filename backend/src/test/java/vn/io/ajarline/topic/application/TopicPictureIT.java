package vn.io.ajarline.topic.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import vn.io.ajarline.media.contract.MediaLookup;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.topic.contract.TopicCreateInput;
import vn.io.ajarline.topic.contract.TopicCreator;
import vn.io.ajarline.topic.contract.TopicEditor;
import vn.io.ajarline.topic.contract.TopicFailureCode;
import vn.io.ajarline.topic.contract.TopicOperationException;
import vn.io.ajarline.topic.contract.TopicRemover;
import vn.io.ajarline.topic.contract.TopicUpdateInput;
import vn.io.ajarline.topic.contract.TopicView;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class,
        MediaStorageTestConfiguration.class})
class TopicPictureIT {

    @Autowired private TopicCreator creator;
    @Autowired private TopicEditor editor;
    @Autowired private TopicRemover remover;
    @Autowired private JdbcTemplate jdbc;

    @MockitoBean private MediaLookup mediaLookup;

    private UUID imageId;

    @BeforeEach
    void insertAnImage() {
        cleanUp();
        imageId = MediaAssetRows.insert(
                jdbc, MediaAssetRows.sha('a'), "OWN", Instant.parse("2026-12-01T00:00:00Z"), null, null, null);
        when(mediaLookup.exists(imageId)).thenReturn(true);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM content_item");
        jdbc.update("DELETE FROM topic");
        jdbc.update("DELETE FROM media_deletion");
        jdbc.update("DELETE FROM media_asset");
    }

    @Test
    void create_ShouldStoreThePicture_WhenTheImageExists() {
        TopicView created = creator.create(new TopicCreateInput("java", "Java", null, true, imageId));

        assertThat(created.pictureMediaId()).isEqualTo(imageId);
        assertThat(pictureOf(created.id())).isEqualTo(imageId);
    }

    @Test
    void create_ShouldWriteNothing_WhenTheImageIsNotInTheLibrary() {
        assertThatThrownBy(() -> creator.create(
                new TopicCreateInput("java", "Java", null, true, UUID.randomUUID())))
                .isInstanceOfSatisfying(TopicOperationException.class, failure ->
                        assertThat(failure.code()).isEqualTo(TopicFailureCode.PICTURE_MEDIA_NOT_FOUND));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM topic", Long.class)).isZero();
    }

    @Test
    void replace_ShouldReportPictureNotFoundAndKeepTheRow_WhenTheForeignKeyRejectsThePicture() {
        UUID missing = UUID.randomUUID();
        when(mediaLookup.exists(missing)).thenReturn(true);
        TopicView created = creator.create(new TopicCreateInput("java", "Java", null, true, null));

        assertThatThrownBy(() -> editor.replace(
                created.id(), new TopicUpdateInput("Java platform", null, true, missing)))
                .isInstanceOfSatisfying(TopicOperationException.class, failure ->
                        assertThat(failure.code()).isEqualTo(TopicFailureCode.PICTURE_MEDIA_NOT_FOUND));

        assertThat(jdbc.queryForObject(
                "SELECT name FROM topic WHERE id = ?", String.class, created.id())).isEqualTo("Java");
        assertThat(pictureOf(created.id())).isNull();
    }

    @Test
    void delete_ShouldKeepTheImage_WhenTheTopicHasAPicture() {
        TopicView created = creator.create(new TopicCreateInput("java", "Java", null, true, imageId));

        remover.delete(created.id());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM topic", Long.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM media_asset", Long.class)).isEqualTo(1);
    }

    private UUID pictureOf(UUID topicId) {
        return jdbc.queryForObject("SELECT picture_media_id FROM topic WHERE id = ?", UUID.class, topicId);
    }
}
