package vn.io.ajarline.topic.application;

import java.util.UUID;
import vn.io.ajarline.media.contract.MediaRef;

/**
 * Holds the public fields of a Topic. It has no active flag because the
 * public never sees it. The picture is null when the Topic has none.
 */
public record PublicTopicView(
        UUID id,
        String slug,
        String name,
        String description,
        MediaRef picture
) {
}
