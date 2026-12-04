package vn.io.ajarline.media.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.media.contract.MediaMetadataInput;
import vn.io.ajarline.media.contract.MediaUploadInput;
import vn.io.ajarline.media.contract.MediaUploadResult;
import vn.io.ajarline.media.contract.MediaUploader;
import vn.io.ajarline.support.ConcurrentActors;
import vn.io.ajarline.support.ImageFixtures;
import vn.io.ajarline.support.LibvipsRequirement;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, MediaStorageTestConfiguration.class})
class MediaConcurrentUploadIT {

    private static final int UPLOADERS = 6;

    @Autowired
    private MediaUploader uploader;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeAll
    static void requireLibvips() {
        LibvipsRequirement.check();
    }

    @BeforeEach
    void clearTables() {
        jdbcTemplate.update("DELETE FROM media_deletion");
        jdbcTemplate.update("DELETE FROM media_asset");
    }

    @Test
    @Timeout(value = 60, unit = TimeUnit.SECONDS)
    void upload_ShouldCreateOneRow_WhenSeveralUploadersSendTheSameImageAtOnce() throws Exception {
        byte[] jpeg = ImageFixtures.noisyJpeg(500, 300);
        String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(jpeg));
        CountDownLatch ready = new CountDownLatch(UPLOADERS);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(UPLOADERS);
        List<Future<ConcurrentActors.Outcome>> actors = new ArrayList<>();
        try {
            for (int i = 0; i < UPLOADERS; i++) {
                actors.add(executor.submit(() -> {
                    ready.countDown();
                    go.await();
                    try {
                        return new ConcurrentActors.Outcome(uploader.upload(new MediaUploadInput(
                                new ByteArrayInputStream(jpeg),
                                new MediaMetadataInput("OWN", null, null, null, null))), null);
                    } catch (Throwable failure) {
                        return new ConcurrentActors.Outcome(null, failure);
                    }
                }));
            }
            ConcurrentActors.awaitLatch(ready, 10, "The uploaders did not start.");
            go.countDown();

            List<ConcurrentActors.Outcome> outcomes = new ArrayList<>();
            for (Future<ConcurrentActors.Outcome> actor : actors) {
                outcomes.add(actor.get(30, TimeUnit.SECONDS));
            }

            assertThat(outcomes).allMatch(ConcurrentActors.Outcome::succeeded);
            assertThat(outcomes.stream().filter(outcome -> ((MediaUploadResult) outcome.result()).created()))
                    .hasSize(1);
            assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM media_asset", Integer.class)).isEqualTo(1);
            Path original = MediaStorageTestConfiguration.storageRoot()
                    .resolve("originals/" + sha.substring(0, 2) + "/" + sha + ".jpg");
            assertThat(HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(original)))).isEqualTo(sha);
        } finally {
            ConcurrentActors.stop(executor, actors.toArray(Future[]::new));
        }
    }
}
