package vn.io.ajarline.media.application;

import java.nio.file.Path;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the media library.
 *
 * @param storageRoot the folder of the file store (originals and public files)
 * @param tempDir the folder for files of uploads that are being processed
 * @param vipsheaderCommand the command that reads the header of an image
 * @param vipsthumbnailCommand the command that makes the resized WebP files
 * @param processingTimeout how long one image command may run before it is killed
 */
@ConfigurationProperties("ajarline.media")
public record MediaProperties(
        Path storageRoot,
        Path tempDir,
        String vipsheaderCommand,
        String vipsthumbnailCommand,
        Duration processingTimeout
) {

    public MediaProperties {
        storageRoot = requirePath(storageRoot, "storage-root");
        tempDir = requirePath(tempDir, "temp-dir");
        requireText(vipsheaderCommand, "vipsheader-command");
        requireText(vipsthumbnailCommand, "vipsthumbnail-command");
        if (processingTimeout == null || processingTimeout.isZero() || processingTimeout.isNegative()) {
            throw new IllegalArgumentException("ajarline.media.processing-timeout must be more than zero");
        }
    }

    private static Path requirePath(Path value, String key) {
        if (value == null) {
            throw new IllegalArgumentException("ajarline.media." + key + " is required");
        }
        return value.toAbsolutePath().normalize();
    }

    private static void requireText(String value, String key) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("ajarline.media." + key + " is required");
        }
    }
}
