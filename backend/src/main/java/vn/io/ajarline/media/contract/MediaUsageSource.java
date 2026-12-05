package vn.io.ajarline.media.contract;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A place that can tell where images are used.
 *
 * <p>The media capability defines this port. A capability that keeps a reference to an image
 * implements it.</p>
 */
public interface MediaUsageSource {

    /**
     * Returns the places of this source that use the given images, for many images at once.
     * An image with no place has no key.
     */
    Map<UUID, List<MediaUsage>> usagesOf(Collection<UUID> mediaIds);
}
