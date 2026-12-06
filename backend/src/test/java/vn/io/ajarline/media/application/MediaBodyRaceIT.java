package vn.io.ajarline.media.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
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
import vn.io.ajarline.content.contract.ContentFailureCode;
import vn.io.ajarline.content.contract.ContentImageException;
import vn.io.ajarline.content.contract.ContentRecordInput;
import vn.io.ajarline.content.contract.CoverSelection;
import vn.io.ajarline.content.contract.NewsContentInput;
import vn.io.ajarline.content.contract.NewsCreator;
import vn.io.ajarline.content.contract.NewsEditor;
import vn.io.ajarline.content.contract.NewsSource;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaOperationException;
import vn.io.ajarline.media.contract.MediaRemover;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class,
        MediaStorageTestConfiguration.class})
class MediaBodyRaceIT {

    private static final int ROUNDS = 30;

    @Autowired private NewsCreator newsCreator;
    @Autowired private NewsEditor newsEditor;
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
        LearningTestData.deleteAll(jdbc);
        jdbc.update("DELETE FROM media_deletion");
        jdbc.update("DELETE FROM media_asset");
    }

    @Test
    void saveAndDelete_ShouldEndInExactlyOneWay_WhenTheyRunAtTheSameTime() throws Exception {
        UUID newsId = newsCreator.create(news("# Body")).record().id();

        for (int round = 0; round < ROUNDS; round++) {
            UUID imageId = MediaAssetRows.insert(jdbc, hexSha(round), "OWN", Instant.now(), null, null, null);
            long revision = jdbc.queryForObject("SELECT revision FROM content_item WHERE id = ?", Long.class, newsId);
            CyclicBarrier start = new CyclicBarrier(2);

            Future<Outcome> save = executor.submit(outcome(start, () ->
                    newsEditor.replace(newsId, revision, news("![a](media:" + imageId + ")"))));
            Future<Outcome> delete = executor.submit(outcome(start, () -> {
                remover.delete(imageId);
                return null;
            }));
            Outcome saved = save.get(20, TimeUnit.SECONDS);
            Outcome deleted = delete.get(20, TimeUnit.SECONDS);

            boolean imageExists = count("media_asset WHERE id = '" + imageId + "'") == 1;
            long usageRows = count("media_usage WHERE media_id = '" + imageId + "'");

            if (saved.failure() == null) {
                assertThat(deleted.failure()).isInstanceOfSatisfying(MediaOperationException.class,
                        failure -> assertThat(failure.code()).isEqualTo(MediaFailureCode.MEDIA_IN_USE));
                assertThat(imageExists).isTrue();
                assertThat(usageRows).isEqualTo(1);
            } else {
                assertThat(saved.failure()).isInstanceOfSatisfying(ContentImageException.class,
                        failure -> assertThat(failure.code()).isEqualTo(ContentFailureCode.BODY_MEDIA_NOT_FOUND));
                assertThat(deleted.failure()).isNull();
                assertThat(imageExists).isFalse();
                assertThat(usageRows).isZero();
            }
            // Reset for the next round. The foreign key lets the image go only when no text has it.
            jdbc.update("UPDATE news SET body_markdown = '# Body' WHERE content_id = ?", newsId);
            jdbc.update("DELETE FROM media_usage WHERE media_id = ?", imageId);
            jdbc.update("DELETE FROM media_asset WHERE id = ?", imageId);
        }
    }

    private long count(String fromAndWhere) {
        return jdbc.queryForObject("SELECT count(*) FROM " + fromAndWhere, Long.class);
    }

    private Callable<Outcome> outcome(CyclicBarrier start, Callable<Object> work) {
        return () -> {
            start.await(10, TimeUnit.SECONDS);
            try {
                work.call();
                return new Outcome(null);
            } catch (Throwable failure) {
                return new Outcome(failure);
            }
        };
    }

    private static String hexSha(int round) {
        return String.format("%064x", round + 1L);
    }

    private static NewsContentInput news(String body) {
        return new NewsContentInput(
                new ContentRecordInput("A news title", "a-news", "Summary", List.of(), CoverSelection.keep()),
                body,
                new NewsSource("A source", "https://example.com/story", null));
    }

    private record Outcome(Throwable failure) {
    }
}
