package vn.io.ajarline.media.application;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaOperationException;

/**
 * A file of an upload in the temp folder, with its SHA-256 and size.
 *
 * <p>Closing it deletes the file and every file made next to it, such as resized variants.
 * A failed delete is logged and never changes the result of the upload.</p>
 */
public final class TempMediaFile implements AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger(TempMediaFile.class);

    private final Path path;
    private final String sha256;
    private final long bytes;

    TempMediaFile(Path path, String sha256, long bytes) {
        this.path = path;
        this.sha256 = sha256;
        this.bytes = bytes;
    }

    public Path path() {
        return path;
    }

    public String sha256() {
        return sha256;
    }

    public long bytes() {
        return bytes;
    }

    /**
     * Reads at most {@code maxBytes} bytes from the start of the file.
     */
    public byte[] readHead(int maxBytes) {
        try (InputStream input = Files.newInputStream(path)) {
            return input.readNBytes(maxBytes);
        } catch (IOException exception) {
            throw new MediaOperationException(
                    MediaFailureCode.STORAGE_FAILURE, "The temp file cannot be read.", exception);
        }
    }

    /**
     * Returns a path next to this file for a result file. {@link #close()} deletes it.
     */
    public Path sibling(String suffix) {
        return path.resolveSibling(path.getFileName() + "." + suffix);
    }

    @Override
    public void close() {
        delete(path);
        try (DirectoryStream<Path> siblings =
                     Files.newDirectoryStream(path.getParent(), path.getFileName() + ".*")) {
            for (Path sibling : siblings) {
                delete(sibling);
            }
        } catch (IOException exception) {
            LOG.warn("Cannot list the files next to the temp file {}", path, exception);
        }
    }

    private void delete(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException exception) {
            LOG.warn("Cannot delete the temp file {}", file, exception);
        }
    }
}
