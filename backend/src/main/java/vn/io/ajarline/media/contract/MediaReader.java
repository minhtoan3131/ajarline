package vn.io.ajarline.media.contract;

import java.util.UUID;

public interface MediaReader {

    /**
     * Returns one page of the library, newest image first and then by id.
     * A page after the last one is empty.
     */
    MediaPage list(MediaListQuery query);

    /**
     * Returns one image with the places that use it.
     *
     * @throws MediaOperationException with MEDIA_NOT_FOUND when no image has the id
     */
    MediaView get(UUID id);
}
