package vn.io.ajarline.media.application;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * The only owner of file names in the media store and of media URLs.
 *
 * <p>Paths are relative to the store root and use "/" as separator. Names come from the
 * SHA-256 of the original file, so a file never changes its content.</p>
 */
@Component
public class MediaFileNaming {
    public static final String ORIGINALS_DIRECTORY = "originals";
    public static final String PUBLIC_DIRECTORY = "public";
    private static final String URL_PREFIX = "/media/";

    private static final Pattern SHA256 = Pattern.compile("[0-9a-f]{64}");
    private static final Pattern EXTENSION = Pattern.compile("[a-z0-9]{2,5}");
    private static final Pattern SERVED_FILE = Pattern.compile(
            "([0-9a-f]{2})/([0-9a-f]{64})(?:-w[1-9][0-9]{0,4}\\.webp|\\.svg)");
    private static final Pattern STORED_FILE = Pattern.compile(
            "(?:originals|public)/([0-9a-f]{2})/([0-9a-f]{64})(?:-w[1-9][0-9]{0,4})?\\.[a-z0-9]{2,5}");
    private static final Pattern STORE_TEMP_FILE = Pattern.compile(
            "(?:originals|public)/[0-9a-f]{2}/\\.tmp-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    public String originalPath(String sha256, String extension) {
        if (!EXTENSION.matcher(extension).matches()) {
            throw new IllegalArgumentException("Invalid file extension: " + extension);
        }
        return ORIGINALS_DIRECTORY + "/" + shard(sha256) + "/" + sha256 + "." + extension;
    }

    public String variantPath(String sha256, int width) {
        return PUBLIC_DIRECTORY + "/" + shard(sha256) + "/" + variantFileName(sha256, width);
    }

    public String svgPath(String sha256) {
        return PUBLIC_DIRECTORY + "/" + shard(sha256) + "/" + sha256 + ".svg";
    }

    public String variantUrl(String sha256, int width) {
        return URL_PREFIX + shard(sha256) + "/" + variantFileName(sha256, width);
    }

    public String svgUrl(String sha256) {
        return URL_PREFIX + shard(sha256) + "/" + sha256 + ".svg";
    }

    /**
     * Returns the value of an img srcset: one "url widthw" entry for each width.
     */
    public String srcset(String sha256, List<Integer> widths) {
        return widths.stream()
                .map(width -> variantUrl(sha256, width) + " " + width + "w")
                .collect(Collectors.joining(", "));
    }

    /**
     * Maps the two parts of a request path to a file under the public directory.
     * Returns empty when the name does not match the exact pattern of a served file.
     */
    public Optional<String> publicFilePath(String shard, String fileName) {
        String candidate = shard + "/" + fileName;
        var matcher = SERVED_FILE.matcher(candidate);
        if (!matcher.matches() || !matcher.group(2).startsWith(matcher.group(1))) {
            return Optional.empty();
        }
        return Optional.of(PUBLIC_DIRECTORY + "/" + candidate);
    }

    /**
     * Returns the SHA-256 of the original that a stored file belongs to. Returns empty when the
     * path is not the exact name of a file that the store writes.
     */
    public Optional<String> sha256Of(String relativePath) {
        var matcher = STORED_FILE.matcher(relativePath);
        if (!matcher.matches() || !matcher.group(2).startsWith(matcher.group(1))) {
            return Optional.empty();
        }
        return Optional.of(matcher.group(2));
    }

    /**
     * Tells whether the path is the hidden name that the store gives a file while it is being written.
     */
    public boolean isStoreTempFile(String relativePath) {
        return STORE_TEMP_FILE.matcher(relativePath).matches();
    }

    /**
     * Returns the content type of a public file from its extension, or empty for any other file.
     */
    public Optional<String> contentType(String fileName) {
        if (fileName.endsWith(".webp")) {
            return Optional.of("image/webp");
        }
        if (fileName.endsWith(".svg")) {
            return Optional.of("image/svg+xml");
        }
        return Optional.empty();
    }

    private String variantFileName(String sha256, int width) {
        return sha256 + "-w" + width + ".webp";
    }

    private String shard(String sha256) {
        if (!SHA256.matcher(sha256).matches()) {
            throw new IllegalArgumentException("Invalid SHA-256 value.");
        }
        return sha256.substring(0, 2);
    }
}
