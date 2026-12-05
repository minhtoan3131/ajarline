package vn.io.ajarline.media.application;

import java.util.List;
import java.util.Optional;
import org.springframework.core.io.Resource;

/**
 * The store for media files. A file path is relative to the store root.
 */
public interface MediaStorage {

    /**
     * Puts the files in the store. Each file appears under its final name only when it is
     * complete. A file that already exists is replaced by the same content.
     *
     * @throws vn.io.ajarline.media.contract.MediaOperationException with STORAGE_FAILURE when a file cannot be stored
     */
    void store(List<MediaFileToStore> files);

    /**
     * Returns the file at the path, or empty when there is no such regular file in the store.
     * A path outside the store gives empty too.
     */
    Optional<Resource> read(String relativePath);

    /**
     * Lists every regular file in the store, including hidden files that a failed store left.
     *
     * @throws vn.io.ajarline.media.contract.MediaOperationException with STORAGE_FAILURE when the store cannot be read
     */
    List<StoredFile> list();

    /**
     * Deletes the file at the path. A file that does not exist is not an error.
     *
     * @throws vn.io.ajarline.media.contract.MediaOperationException with STORAGE_FAILURE when the file cannot be deleted
     */
    void delete(String relativePath);
}
