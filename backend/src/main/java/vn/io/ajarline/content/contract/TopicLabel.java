package vn.io.ajarline.content.contract;

import java.util.UUID;
import vn.io.ajarline.media.contract.MediaRef;

/**
 * Holds the public identity of one Topic shown with content. The picture is null when the Topic
 * has none.
 */
public record TopicLabel(
        UUID id,
        String slug,
        String name,
        MediaRef picture
) {
}
