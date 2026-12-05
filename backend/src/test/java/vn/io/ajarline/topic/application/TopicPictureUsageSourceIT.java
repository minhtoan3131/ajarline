package vn.io.ajarline.topic.application;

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
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.TopicTestData;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, MediaStorageTestConfiguration.class})
class TopicPictureUsageSourceIT {

    private static final UUID FIRST = TopicTestData.uuid(1);
    private static final UUID SECOND = TopicTestData.uuid(2);

    @Autowired private MediaReader reader;
    @Autowired private MediaRemover remover;
    @Autowired private JdbcTemplate jdbc;

    private UUID imageId;

    @BeforeEach
    void insertAnImageAndTwoTopics() {
        cleanUp();
        imageId = MediaAssetRows.insert(
                jdbc, MediaAssetRows.sha('a'), "OWN", Instant.parse("2026-12-01T00:00:00Z"), null, null, null);
        TopicTestData.insertTopic(jdbc, FIRST, "first", "First", true);
        TopicTestData.insertTopic(jdbc, SECOND, "second", "Second", false);
        jdbc.update("UPDATE topic SET picture_media_id = ?", imageId);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM content_item");
        jdbc.update("DELETE FROM topic");
        jdbc.update("DELETE FROM media_deletion");
        jdbc.update("DELETE FROM media_asset");
    }

    @Test
    void usages_ShouldListEveryTopicThatUsesTheImage_WhenTopicsAreActiveOrNot() {
        assertThat(reader.get(imageId).usages())
                .extracting(MediaUsage::kind, MediaUsage::topicId, MediaUsage::title)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(MediaUsageKind.TOPIC_PICTURE, FIRST, "First"),
                        org.assertj.core.groups.Tuple.tuple(MediaUsageKind.TOPIC_PICTURE, SECOND, "Second"));
        assertThat(reader.get(imageId).usages()).allSatisfy(usage -> assertThat(usage.contentId()).isNull());
    }

    @Test
    void delete_ShouldBeRefusedThenAllowed_WhenThePictureIsRemoved() {
        assertThatThrownBy(() -> remover.delete(imageId)).isInstanceOfSatisfying(
                MediaOperationException.class,
                failure -> assertThat(failure.code()).isEqualTo(MediaFailureCode.MEDIA_IN_USE));

        jdbc.update("UPDATE topic SET picture_media_id = NULL");
        remover.delete(imageId);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM media_asset", Long.class)).isZero();
    }
}
