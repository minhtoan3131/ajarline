package vn.io.ajarline.support;

import java.nio.file.Path;
import java.time.Duration;
import vn.io.ajarline.media.application.MediaProperties;

public final class MediaTestData {

    private MediaTestData() {
    }

    public static MediaProperties properties(Path storageRoot, Path tempDir) {
        return new MediaProperties(storageRoot, tempDir, "vipsheader", "vipsthumbnail", Duration.ofSeconds(60));
    }

    public static MediaProperties properties(
            Path storageRoot, Path tempDir, String vipsheaderCommand, Duration timeout) {
        return new MediaProperties(storageRoot, tempDir, vipsheaderCommand, "vipsthumbnail", timeout);
    }
}
