package vn.io.ajarline.content.contract;

import java.util.UUID;

/**
 * The rule for the images inside a Markdown text. Content owns it.
 *
 * <p>A service that saves Markdown calls it in two steps. It calls {@link #requireUsable} before
 * the first write, so a bad image leaves nothing behind. It calls {@link #replaceUsages} after the
 * writes. Both steps need the caller's transaction.</p>
 */
public interface ContentImages {

    /**
     * Reads the images of the text. An image is allowed only with a {@code media:} source and an
     * id that is in the library. The sources are checked first, then the ids, in one query.
     *
     * @throws ContentImageException with {@link ContentFailureCode#IMAGE_SOURCE_NOT_ALLOWED}
     *         when some images use another source, or with
     *         {@link ContentFailureCode#BODY_MEDIA_NOT_FOUND} when some ids are not in the library
     */
    BodyImages requireUsable(String markdown);

    /**
     * Makes the places of use of the content equal to the given images and writes the change at
     * once. The content row must exist.
     *
     * @throws IllegalArgumentException when the images were not made by {@link #requireUsable}
     * @throws ContentImageException with {@link ContentFailureCode#BODY_MEDIA_NOT_FOUND} when an
     *         image was deleted after the check
     */
    void replaceUsages(UUID contentId, BodyImages images);

    /**
     * Requires every image of the text to have an alt text. A blank alt counts as no alt. It needs
     * no transaction, because it reads only the text.
     *
     * @throws ContentOperationException with {@link ContentFailureCode#CONTENT_IMAGE_ALT_REQUIRED}
     *         for the first image without an alt
     */
    void requireDescribed(String markdown);
}
