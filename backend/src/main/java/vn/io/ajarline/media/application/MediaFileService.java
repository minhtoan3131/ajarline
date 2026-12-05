package vn.io.ajarline.media.application;

import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import vn.io.ajarline.media.infrastructure.persistence.MediaAssetJpaRepository;

/**
 * Finds the public files that the media route may send.
 */
@Service
public class MediaFileService {
    private static final Logger LOG = LoggerFactory.getLogger(MediaFileService.class);

    private final MediaFileNaming naming;
    private final MediaStorage storage;
    private final MediaAssetJpaRepository assets;

    public MediaFileService(MediaFileNaming naming, MediaStorage storage, MediaAssetJpaRepository assets) {
        this.naming = naming;
        this.storage = storage;
        this.assets = assets;
    }

    /**
     * Returns the file for the two parts of a request path. Empty means "send 404": the name is not
     * a served name, or the file is not in the store.
     */
    public Optional<MediaFile> find(String shard, String fileName) {
        Optional<String> path = naming.publicFilePath(shard, fileName);
        Optional<String> contentType = naming.contentType(fileName);
        if (path.isEmpty() || contentType.isEmpty()) {
            return Optional.empty();
        }
        Optional<MediaFile> file = storage.read(path.get())
                .map(content -> new MediaFile(content, contentType.get()));
        if (file.isEmpty()) {
            logWhenTheImageStillExists(path.get());
        }
        return file;
    }

    private void logWhenTheImageStillExists(String path) {
        naming.sha256Of(path)
                .filter(assets::existsBySha256)
                .ifPresent(sha256 -> LOG.error("The file of an existing image is missing from the store: {}", path));
    }
}
