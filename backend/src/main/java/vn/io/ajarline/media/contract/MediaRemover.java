package vn.io.ajarline.media.contract;

import java.util.UUID;

public interface MediaRemover {

    /**
     * Deletes the row of an image that is not used. The files stay in the store until
     * the cleanup job removes them.
     *
     * @throws MediaOperationException with MEDIA_NOT_FOUND when no image has the id,
     *         or MEDIA_IN_USE when a place still uses the image
     */
    void delete(UUID id);
}
