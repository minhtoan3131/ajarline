package vn.io.ajarline.media.application;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.stereotype.Component;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaOperationException;

/**
 * Writes uploaded content to the temp folder.
 */
@Component
public class MediaTempFiles {
    private final Path tempDir;

    public MediaTempFiles(MediaProperties properties) {
        this.tempDir = properties.tempDir();
    }

    /**
     * Copies the stream to a new temp file and calculates its SHA-256 while copying.
     * The stream is closed.
     *
     * @throws MediaOperationException with STORAGE_FAILURE when the file cannot be written
     */
    public TempMediaFile write(InputStream input) {
        Path file = null;
        try {
            Files.createDirectories(tempDir);
            file = Files.createTempFile(tempDir, "upload-", ".tmp");
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            long bytes;
            try (DigestInputStream digesting = new DigestInputStream(input, digest)) {
                bytes = Files.copy(digesting, file, StandardCopyOption.REPLACE_EXISTING);
            }
            return new TempMediaFile(file, HexFormat.of().formatHex(digest.digest()), bytes);
        } catch (IOException exception) {
            deleteQuietly(file);
            throw new MediaOperationException(
                    MediaFailureCode.STORAGE_FAILURE, "The upload cannot be written to the temp folder.", exception);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available.", exception);
        }
    }

    private void deleteQuietly(Path file) {
        if (file == null) {
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // The temp folder is not a source of truth; a leftover file does no harm.
        }
    }
}
