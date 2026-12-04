package vn.io.ajarline.media.application;

import java.util.List;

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
}
