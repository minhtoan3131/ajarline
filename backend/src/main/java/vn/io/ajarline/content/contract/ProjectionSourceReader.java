package vn.io.ajarline.content.contract;

import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Reads what is needed to build derived data of a content item.
 *
 * <p>The revision has its own methods, so a caller can check or lock it without reading
 * the whole item. Every method must run inside the transaction of the caller.</p>
 */
public interface ProjectionSourceReader {

    /**
     * Returns the current revision, or empty when the item does not exist.
     */
    OptionalLong revisionOf(UUID contentId);

    /**
     * Locks the item until the transaction ends, then returns its current revision.
     * No other transaction can change the item during that time. Returns empty when the
     * item does not exist.
     */
    OptionalLong lockRevisionOf(UUID contentId);

    /**
     * Returns the source data of the item, or empty when the item does not exist.
     *
     * @throws IllegalStateException when an Article or News item has no subtype row
     */
    Optional<ProjectionSource> sourceOf(UUID contentId);
}
