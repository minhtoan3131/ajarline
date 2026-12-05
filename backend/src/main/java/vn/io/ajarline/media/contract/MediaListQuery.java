package vn.io.ajarline.media.contract;

import java.util.Set;

/**
 * The checked query of the media library.
 *
 * <p>An empty {@code licenses} set means every license. {@code q} is trimmed, or null when there
 * is no text filter. {@code page} starts at 0.</p>
 */
public record MediaListQuery(Set<MediaLicense> licenses, String q, int page, int pageSize) {

    public MediaListQuery {
        licenses = Set.copyOf(licenses);
    }
}
