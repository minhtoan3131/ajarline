package vn.io.ajarline.media.contract;

import java.util.List;
import java.util.UUID;

/**
 * A place that can tell where an image is used.
 *
 * <p>The media capability defines this port. A capability that keeps a reference to an image
 * implements it.</p>
 */
public interface MediaUsageSource {

    /**
     * Returns the places of this source that use the image. The list is empty when there is none.
     */
    List<MediaUsage> usagesOf(UUID mediaId);
}
