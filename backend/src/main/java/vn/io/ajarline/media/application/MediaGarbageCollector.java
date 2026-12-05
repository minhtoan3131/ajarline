package vn.io.ajarline.media.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import vn.io.ajarline.media.infrastructure.persistence.MediaAssetJpaRepository;
import vn.io.ajarline.media.infrastructure.persistence.MediaDeletionEntity;
import vn.io.ajarline.media.infrastructure.persistence.MediaDeletionJpaRepository;

/**
 * Deletes media files that no image needs.
 *
 * <p>A file that has an image is kept. The files of a deleted image go when the delete mark is old
 * enough. A file with no image and no mark is an orphan and goes when it is old enough. A file whose
 * name is not a name of the store is never touched.</p>
 */
@Service
public class MediaGarbageCollector {
    private static final Logger LOG = LoggerFactory.getLogger(MediaGarbageCollector.class);

    private final MediaStorage storage;
    private final MediaFileNaming naming;
    private final MediaAssetJpaRepository assets;
    private final MediaDeletionJpaRepository deletions;
    private final MediaGcProperties properties;
    private final Clock clock;

    public MediaGarbageCollector(MediaStorage storage, MediaFileNaming naming, MediaAssetJpaRepository assets,
                                 MediaDeletionJpaRepository deletions, MediaGcProperties properties, Clock clock) {
        this.storage = storage;
        this.naming = naming;
        this.assets = assets;
        this.deletions = deletions;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Runs one pass over the store.
     *
     * @return the number of files deleted
     */
    public int run() {
        Instant now = clock.instant();
        // Files of one image share a hash, so each hash is asked only once in a pass.
        Map<String, ImageState> states = new HashMap<>();
        int deleted = 0;
        for (StoredFile file : storage.list()) {
            try {
                if (shouldDelete(file, now, states)) {
                    storage.delete(file.relativePath());
                    deleted++;
                }
            } catch (RuntimeException exception) {
                LOG.warn("A media file could not be cleaned up: {}", file.relativePath(), exception);
            }
        }
        LOG.info("Media cleanup deleted {} file(s).", deleted);
        return deleted;
    }

    private boolean shouldDelete(StoredFile file, Instant now, Map<String, ImageState> states) {
        if (naming.isStoreTempFile(file.relativePath())) {
            return isOlderThan(file, properties.orphanAge(), now);
        }
        Optional<String> sha256 = naming.sha256Of(file.relativePath());
        if (sha256.isEmpty()) {
            return false;
        }
        ImageState state = states.computeIfAbsent(sha256.get(), this::stateOf);
        if (state.hasImage()) {
            return false;
        }
        if (state.deletedAt() != null) {
            return !now.isBefore(state.deletedAt().plus(properties.deletedAge()));
        }
        return isOlderThan(file, properties.orphanAge(), now);
    }

    private ImageState stateOf(String sha256) {
        boolean hasImage = assets.existsBySha256(sha256);
        Instant deletedAt = deletions.findById(sha256)
                .map(MediaDeletionEntity::getDeletedAt)
                .orElse(null);
        return new ImageState(hasImage, deletedAt);
    }

    private static boolean isOlderThan(StoredFile file, Duration age, Instant now) {
        return !file.lastModified().isAfter(now.minus(age));
    }

    private record ImageState(boolean hasImage, Instant deletedAt) {
    }
}
