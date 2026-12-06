package vn.io.ajarline.content.application;

import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * The only image source that content accepts: {@code media:} and the id of a library image.
 */
final class MediaReference {

    private static final String SCHEME = "media:";
    private static final Pattern UUID_TEXT = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private MediaReference() {
    }

    /**
     * The scheme can have any letter case. The id must have 36 characters with hyphens.
     */
    static Optional<UUID> parse(String source) {
        if (source == null || !source.regionMatches(true, 0, SCHEME, 0, SCHEME.length())) {
            return Optional.empty();
        }
        String text = source.substring(SCHEME.length());
        if (!UUID_TEXT.matcher(text).matches()) {
            return Optional.empty();
        }
        return Optional.of(UUID.fromString(text));
    }

    static String sourceOf(UUID id) {
        return SCHEME + id;
    }
}
