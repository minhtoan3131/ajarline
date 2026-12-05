package vn.io.ajarline.media.contract;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Lets another capability ask the media library. It only reads.
 */
public interface MediaLookup {

    /**
     * Tells whether the library has an image with this id. It does not build the image reference.
     */
    boolean exists(UUID mediaId);

    /**
     * Reads many images with one query. An unknown id has no key.
     * An empty input gives an empty map and reads nothing.
     */
    Map<UUID, MediaRef> refsOf(Collection<UUID> mediaIds);
}
