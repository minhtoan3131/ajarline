package vn.io.ajarline.media.contract;

import java.time.Instant;
import java.util.List;

/**
 * An image as the Admin sees it. It is not a database entity and not an HTTP response.
 */
public record MediaView(
        MediaRef ref,
        MediaKind kind,
        String originalMime,
        long bytes,
        String sha256,
        MediaLicense license,
        String sourceUrl,
        String altDefault,
        String note,
        String variantPolicy,
        List<MediaUsage> usages,
        Instant createdAt,
        Instant updatedAt
) {
}
