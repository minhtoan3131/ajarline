package vn.io.ajarline.media.infrastructure;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import vn.io.ajarline.media.application.MediaFileToStore;
import vn.io.ajarline.media.application.MediaProperties;
import vn.io.ajarline.media.application.MediaStorage;
import vn.io.ajarline.media.application.StoredFile;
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

    @Override
    public Optional<Resource> read(String relativePath) {
        return resolve(relativePath)
                .filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                .map(FileSystemResource::new);
    }

    @Override
    public List<StoredFile> list() {
        List<StoredFile> files = new ArrayList<>();
        if (!Files.isDirectory(root)) {
            return files;
        }
        try {
            Files.walkFileTree(root, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
                    if (attributes.isRegularFile()) {
                        files.add(new StoredFile(
                                root.relativize(file).toString().replace('\\', '/'),
                                attributes.lastModifiedTime().toInstant()));
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exception) {
                    // A file that vanished while we walk is not a reason to stop.
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException exception) {
            throw new MediaOperationException(
                    MediaFailureCode.STORAGE_FAILURE, "The store cannot be listed.", exception);
        }
        return files;
    }

    @Override
    public void delete(String relativePath) {
        Path target = resolve(relativePath).orElseThrow(
                () -> new IllegalArgumentException("The path is outside the store: " + relativePath));
        try {
            Files.deleteIfExists(target);
        } catch (IOException exception) {
            throw new MediaOperationException(
                    MediaFailureCode.STORAGE_FAILURE, "A file cannot be deleted.", exception);
        }
    }

    private void storeOne(MediaFileToStore file) {
        Path target = resolve(file.relativePath()).orElseThrow(
                () -> new IllegalArgumentException("The path is outside the store: " + file.relativePath()));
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

    /**
     * Maps a relative path to a file inside the root. The names come from MediaFileNaming;
     * this check is the last guard against a path outside the root or the root itself.
     */
    private Optional<Path> resolve(String relativePath) {
        Path target = root.resolve(relativePath).normalize();
        if (!target.startsWith(root) || target.equals(root)) {
            return Optional.empty();
        }
        return Optional.of(target);
    }

    private void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // The garbage collector removes a leftover hidden file later.
        }
    }
}
