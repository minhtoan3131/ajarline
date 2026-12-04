package vn.io.ajarline.media.application;

import java.nio.file.Path;

/**
 * A file to put in the store: where it is now and its path in the store.
 */
public record MediaFileToStore(String relativePath, Path source) {
}
