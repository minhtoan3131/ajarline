package vn.io.ajarline.media.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaOperationException;
import vn.io.ajarline.media.contract.MediaRemover;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.topic.contract.TopicCreateInput;
import vn.io.ajarline.topic.contract.TopicCreator;
import vn.io.ajarline.topic.contract.TopicEditor;
import vn.io.ajarline.topic.contract.TopicFailureCode;
import vn.io.ajarline.topic.contract.TopicOperationException;
import vn.io.ajarline.topic.contract.TopicUpdateInput;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class,
        MediaStorageTestConfiguration.class})
class MediaTopicPictureRaceIT {

    private static final int ROUNDS = 30;

    @Autowired private TopicCreator creator;
    @Autowired private TopicEditor editor;
    @Autowired private MediaRemover remover;
    @Autowired private JdbcTemplate jdbc;

    private ExecutorService executor;

    @BeforeEach
    void prepare() {
        cleanUp();
        executor = Executors.newFixedThreadPool(2);
    }

    @AfterEach
    void cleanUp() {
        if (executor != null) {
            executor.shutdownNow();
        }
        jdbc.update("DELETE FROM content_item");
        jdbc.update("DELETE FROM topic");
        jdbc.update("DELETE FROM media_deletion");
        jdbc.update("DELETE FROM media_asset");
    }

    @Test
    void attachAndDelete_ShouldEndInExactlyOneWay_WhenTheyRunAtTheSameTime() throws Exception {
        UUID topicId = creator.create(new TopicCreateInput("java", "Java", null, true, null)).id();
        int attachedWins = 0;
        int deleteWins = 0;

        for (int round = 0; round < ROUNDS; round++) {
            UUID imageId = MediaAssetRows.insert(
                    jdbc, String.format("%064x", round + 1L), "OWN", Instant.now(), null, null, null);
            CyclicBarrier start = new CyclicBarrier(2);

            Future<Throwable> attach = executor.submit(outcome(start, () ->
                    editor.replace(topicId, new TopicUpdateInput("Java", null, true, imageId))));
            Future<Throwable> delete = executor.submit(outcome(start, () -> {
                remover.delete(imageId);
                return null;
            }));
            Throwable attachFailure = attach.get(20, TimeUnit.SECONDS);
            Throwable deleteFailure = delete.get(20, TimeUnit.SECONDS);

            boolean imageExists = jdbc.queryForObject(
                    "SELECT count(*) FROM media_asset WHERE id = ?", Long.class, imageId) == 1;
            UUID picture = jdbc.queryForObject(
                    "SELECT picture_media_id FROM topic WHERE id = ?", UUID.class, topicId);

            if (attachFailure == null) {
                attachedWins++;
                assertThat(deleteFailure).isInstanceOfSatisfying(MediaOperationException.class,
                        failure -> assertThat(failure.code()).isEqualTo(MediaFailureCode.MEDIA_IN_USE));
                assertThat(imageExists).isTrue();
                assertThat(picture).isEqualTo(imageId);
            } else {
                deleteWins++;
                assertThat(attachFailure).isInstanceOfSatisfying(TopicOperationException.class,
                        failure -> assertThat(failure.code()).isEqualTo(TopicFailureCode.PICTURE_MEDIA_NOT_FOUND));
                assertThat(deleteFailure).isNull();
                assertThat(imageExists).isFalse();
                assertThat(picture).isNull();
            }
            jdbc.update("UPDATE topic SET picture_media_id = NULL WHERE id = ?", topicId);
            jdbc.update("DELETE FROM media_asset WHERE id = ?", imageId);
        }

        assertThat(attachedWins + deleteWins).isEqualTo(ROUNDS);
    }

    private Callable<Throwable> outcome(CyclicBarrier start, Callable<Object> work) {
        return () -> {
            start.await(10, TimeUnit.SECONDS);
            try {
                work.call();
                return null;
            } catch (Throwable failure) {
                return failure;
            }
        };
    }
}
