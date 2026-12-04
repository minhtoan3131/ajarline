package vn.io.ajarline.media.infrastructure;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.io.ajarline.media.application.MediaFileToStore;
import vn.io.ajarline.media.application.MediaProperties;
import vn.io.ajarline.media.application.MediaStorage;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaOperationException;

/**
 * Keeps media files on the local disk under the configured root.
 *
 * <p>Each file is copied to a hidden name in its target folder and then renamed. A rename
 * inside one folder is atomic, so a reader never sees half of a file.</p>
 */
@Component
public class FileSystemMediaStorage implements MediaStorage {
    private final Path root;

    public FileSystemMediaStorage(MediaProperties properties) {
        this.root = properties.storageRoot();
    }

    @Override
    public void store(List<MediaFileToStore> files) {
        for (MediaFileToStore file : files) {
            storeOne(file);
        }
    }

    private void storeOne(MediaFileToStore file) {
        Path target = root.resolve(file.relativePath()).normalize();
        // The names come from MediaFileNaming. This check is the last guard against a path outside the root.
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("The path is outside the store: " + file.relativePath());
        }
        Path hidden = target.resolveSibling(".tmp-" + UUID.randomUUID());
        try {
            Files.createDirectories(target.getParent());
            Files.copy(file.source(), hidden, StandardCopyOption.REPLACE_EXISTING);
            Files.move(hidden, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException exception) {
            deleteQuietly(hidden);
            throw new MediaOperationException(
                    MediaFailureCode.STORAGE_FAILURE, "A file cannot be stored.", exception);
        }
    }

    private void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // The garbage collector removes a leftover hidden file later.
        }
    }
}
