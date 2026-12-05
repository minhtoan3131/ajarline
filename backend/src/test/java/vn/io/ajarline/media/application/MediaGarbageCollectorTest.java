package vn.io.ajarline.media.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import vn.io.ajarline.media.infrastructure.persistence.MediaAssetJpaRepository;
import vn.io.ajarline.media.infrastructure.persistence.MediaDeletionEntity;
import vn.io.ajarline.media.infrastructure.persistence.MediaDeletionJpaRepository;

class MediaGarbageCollectorTest {

    private static final Instant NOW = Instant.parse("2026-12-05T03:30:00Z");
    private static final String SHA = "ab" + "c".repeat(62);
    private static final String OTHER_SHA = "cd" + "e".repeat(62);
    private static final String ORIGINAL = "originals/ab/" + SHA + ".jpg";
    private static final String VARIANT = "public/ab/" + SHA + "-w480.webp";
    private static final String OTHER_VARIANT = "public/cd/" + OTHER_SHA + "-w480.webp";

    private final FakeStorage storage = new FakeStorage();
    private final MediaAssetJpaRepository assets = mock(MediaAssetJpaRepository.class);
    private final MediaDeletionJpaRepository deletions = mock(MediaDeletionJpaRepository.class);
    private final MediaGcProperties properties =
            new MediaGcProperties(true, "0 30 3 * * *", Duration.ofHours(24), Duration.ofDays(35));
    private final MediaGarbageCollector collector = new MediaGarbageCollector(
            storage, new MediaFileNaming(), assets, deletions, properties,
            Clock.fixed(NOW, ZoneOffset.UTC));

    private static Instant ago(Duration age) {
        return NOW.minus(age);
    }

    private void markDeleted(String sha256, Duration agoFromNow) {
        MediaDeletionEntity mark = mock(MediaDeletionEntity.class);
        when(mark.getDeletedAt()).thenReturn(ago(agoFromNow));
        when(deletions.findById(sha256)).thenReturn(Optional.of(mark));
    }

    @Test
    void run_ShouldKeepEveryFile_WhenTheImageStillExists() {
        when(assets.existsBySha256(SHA)).thenReturn(true);
        storage.add(ORIGINAL, ago(Duration.ofDays(400)));
        storage.add(VARIANT, ago(Duration.ofDays(400)));

        assertThat(collector.run()).isZero();
        assertThat(storage.deleted).isEmpty();
    }

    @Test
    void run_ShouldKeepAnOrphanYoungerThanOneDay_WhenNoImageAndNoMarkExist() {
        storage.add(VARIANT, ago(Duration.ofHours(23).plusMinutes(59)));
        storage.add(ORIGINAL, ago(Duration.ofMinutes(1)));

        assertThat(collector.run()).isZero();
        assertThat(storage.deleted).isEmpty();
    }

    @Test
    void run_ShouldDeleteAnOrphanOlderThanOneDay_WhenNoImageAndNoMarkExist() {
        storage.add(VARIANT, ago(Duration.ofHours(24).plusMinutes(1)));

        assertThat(collector.run()).isEqualTo(1);
        assertThat(storage.deleted).containsExactly(VARIANT);
    }

    @Test
    void run_ShouldKeepFilesOfADeletedImage_WhenTheMarkIsYoungerThan35Days() {
        markDeleted(SHA, Duration.ofDays(34));
        // The file itself is old: only the mark decides.
        storage.add(ORIGINAL, ago(Duration.ofDays(400)));
        storage.add(VARIANT, ago(Duration.ofDays(400)));

        assertThat(collector.run()).isZero();
        assertThat(storage.deleted).isEmpty();
    }

    @Test
    void run_ShouldDeleteFilesOfADeletedImage_WhenTheMarkIsOlderThan35Days() {
        markDeleted(SHA, Duration.ofDays(36));
        // The file is new: the age of the file does not matter for a deleted image.
        storage.add(ORIGINAL, ago(Duration.ofMinutes(5)));
        storage.add(VARIANT, ago(Duration.ofMinutes(5)));

        assertThat(collector.run()).isEqualTo(2);
        assertThat(storage.deleted).containsExactlyInAnyOrder(ORIGINAL, VARIANT);
    }

    @Test
    void run_ShouldKeepFiles_WhenTheImageWasUploadedAgainAfterTheMark() {
        // The upload removes the mark, but a row and a stale mark together must still keep the files.
        when(assets.existsBySha256(SHA)).thenReturn(true);
        markDeleted(SHA, Duration.ofDays(60));
        storage.add(VARIANT, ago(Duration.ofDays(60)));

        assertThat(collector.run()).isZero();
    }

    @Test
    void run_ShouldDeleteOldHiddenFilesOfTheStore_WhenAWriteWasCut() {
        storage.add("public/ab/.tmp-0b9d3a1e-6f3a-4c8e-9a52-1f0f6c4d7e10", ago(Duration.ofHours(25)));
        storage.add("public/ab/.tmp-1b9d3a1e-6f3a-4c8e-9a52-1f0f6c4d7e10", ago(Duration.ofMinutes(10)));

        assertThat(collector.run()).isEqualTo(1);
        assertThat(storage.deleted).containsExactly("public/ab/.tmp-0b9d3a1e-6f3a-4c8e-9a52-1f0f6c4d7e10");
    }

    @Test
    void run_ShouldNeverTouchAFileWithAnUnknownName_WhenItIsVeryOld() {
        storage.add("notes.txt", ago(Duration.ofDays(900)));
        storage.add("public/ab/readme.md", ago(Duration.ofDays(900)));
        storage.add("public/ab/.tmp-left-over", ago(Duration.ofDays(900)));

        assertThat(collector.run()).isZero();
        assertThat(storage.deleted).isEmpty();
    }

    @Test
    void run_ShouldAskTheDatabaseOncePerImage_WhenManyFilesShareAHash() {
        storage.add(ORIGINAL, ago(Duration.ofDays(2)));
        storage.add(VARIANT, ago(Duration.ofDays(2)));

        collector.run();

        verify(assets, times(1)).existsBySha256(SHA);
    }

    @Test
    void run_ShouldGoOnWithOtherFiles_WhenOneFileCannotBeDeleted() {
        storage.add(VARIANT, ago(Duration.ofDays(2)));
        storage.add(OTHER_VARIANT, ago(Duration.ofDays(2)));
        storage.failOn.add(VARIANT);

        assertThat(collector.run()).isEqualTo(1);
        assertThat(storage.deleted).containsExactly(OTHER_VARIANT);
    }

    private static final class FakeStorage implements MediaStorage {
        private final List<StoredFile> files = new ArrayList<>();
        private final List<String> deleted = new ArrayList<>();
        private final List<String> failOn = new ArrayList<>();

        void add(String path, Instant lastModified) {
            files.add(new StoredFile(path, lastModified));
        }

        @Override
        public void store(List<MediaFileToStore> toStore) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<Resource> read(String relativePath) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<StoredFile> list() {
            return List.copyOf(files);
        }

        @Override
        public void delete(String relativePath) {
            if (failOn.contains(relativePath)) {
                throw new IllegalStateException("The disk refuses.");
            }
            deleted.add(relativePath);
        }
    }
}
