package vn.io.ajarline.media.contract;

import java.util.UUID;

/**
 * A place that uses an image. Only the field that fits the kind has a value.
 */
public record MediaUsage(MediaUsageKind kind, UUID contentId, UUID topicId, String title) {
}
