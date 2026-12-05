package vn.io.ajarline.media.application;

import java.time.Instant;

/**
 * A file in the media store.
 *
 * @param relativePath the path from the store root, with "/" as separator
 * @param lastModified when the file was last written
 */
public record StoredFile(String relativePath, Instant lastModified) {
}
