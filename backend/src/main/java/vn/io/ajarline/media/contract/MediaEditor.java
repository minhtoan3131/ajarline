package vn.io.ajarline.media.contract;

import java.util.UUID;

public interface MediaEditor {

    /**
     * Replaces the information of an image. The file and its size cannot change.
     *
     * <p>When no value differs from the stored image, nothing is written and {@code updatedAt}
     * does not change.</p>
     *
     * @throws MediaOperationException with VALIDATION_FAILED when a value is invalid,
     *         or MEDIA_NOT_FOUND when no image has the id
     */
    MediaView replace(UUID id, MediaMetadataInput input);
}
