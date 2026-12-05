package vn.io.ajarline.media.api;

import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import vn.io.ajarline.media.application.MediaFile;
import vn.io.ajarline.media.application.MediaFileService;

/**
 * Sends the public media files. The route needs no login.
 */
@RestController
public class MediaFileController {
    // A file name holds the hash of its content, so a name never points to other bytes.
    private static final String CACHE_CONTROL = "public, max-age=31536000, immutable";
    // The file is shown as a plain image: no script, no outside resource, no frame.
    private static final String CONTENT_SECURITY_POLICY = "default-src 'none'; style-src 'unsafe-inline'; sandbox";

    private final MediaFileService files;

    public MediaFileController(MediaFileService files) {
        this.files = files;
    }

    @GetMapping("/media/{shard}/{fileName}")
    public ResponseEntity<Resource> get(@PathVariable String shard, @PathVariable String fileName) {
        MediaFile file = files.find(shard, fileName).orElseThrow(MediaFileNotFoundException::new);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL)
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", CONTENT_SECURITY_POLICY)
                .body(file.content());
    }
}
