package vn.io.ajarline.content.contract;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Editable fields that every content type shares. A type with more fields wraps this record.
 *
 * <p>A type that has no cover passes {@link CoverSelection#keep()}, so the cover is never changed.</p>
 */
public record ContentRecordInput(
        String title,
        String slug,
        String summary,
        List<UUID> topicIds,
        CoverSelection cover
) {

    public ContentRecordInput {
        topicIds = List.copyOf(topicIds);
        Objects.requireNonNull(cover, "cover");
    }
}
