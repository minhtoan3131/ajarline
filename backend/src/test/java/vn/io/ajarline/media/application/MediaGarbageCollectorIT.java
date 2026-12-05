package vn.io.ajarline.media.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, MediaStorageTestConfiguration.class})
class MediaGarbageCollectorIT {

    private static final String USED = MediaAssetRows.sha('a');
    private static final String DELETED_OLD = MediaAssetRows.sha('b');
    private static final String DELETED_NEW = MediaAssetRows.sha('c');
    private static final String ORPHAN = MediaAssetRows.sha('d');

    @Autowired
    private MediaGarbageCollector collector;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Path root;

    @BeforeEach
    void prepareRowsAndFiles() throws Exception {
        root = MediaStorageTestConfiguration.storageRoot();
        jdbcTemplate.update("DELETE FROM media_deletion");
        jdbcTemplate.update("DELETE FROM media_asset");
        MediaAssetRows.insert(jdbcTemplate, USED, "OWN", Instant.now(), null, null, null);
        mark(DELETED_OLD, 40);
        mark(DELETED_NEW, 10);
        for (String sha : new String[]{USED, DELETED_OLD, DELETED_NEW, ORPHAN}) {
            write("public/" + sha.substring(0, 2) + "/" + sha + "-w480.webp", 3);
        }
        write("public/ab/notes.txt", 3);
    }

    private void mark(String sha256, int daysAgo) {
        jdbcTemplate.update(
                "INSERT INTO media_deletion (sha256, deleted_at) VALUES (?, now() - make_interval(days => ?))",
                sha256, daysAgo);
    }

    private void write(String relativePath, int daysOld) throws Exception {
        Path file = root.resolve(relativePath);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "x");
        Files.setLastModifiedTime(file, FileTime.from(Instant.now().minus(daysOld, ChronoUnit.DAYS)));
    }

    private boolean exists(String sha256) {
        return Files.exists(root.resolve("public/" + sha256.substring(0, 2) + "/" + sha256 + "-w480.webp"));
    }

    @Test
    void run_ShouldDeleteOnlyTheFilesThatNoOneNeeds_WhenStoreAndDatabaseAreReal() {
        collector.run();

        assertThat(exists(USED)).isTrue();
        assertThat(exists(DELETED_NEW)).isTrue();
        assertThat(exists(DELETED_OLD)).isFalse();
        assertThat(exists(ORPHAN)).isFalse();
        assertThat(root.resolve("public/ab/notes.txt")).exists();
    }
}
