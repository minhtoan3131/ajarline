package vn.io.ajarline.content.contract;

import java.util.UUID;

/**
 * One revision of one content item that derived data must be built for.
 */
public record ProjectionTarget(UUID contentId, long revision) {
}
