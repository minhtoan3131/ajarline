package vn.io.ajarline.content.contract;

import java.util.List;

/**
 * Tells that a Markdown text has images that content cannot use.
 *
 * <p>The code is {@code IMAGE_SOURCE_NOT_ALLOWED} or {@code BODY_MEDIA_NOT_FOUND}. The list has the
 * sources or the {@code media:} addresses that were rejected, in the order they appear, without
 * repeats. It is empty when an image was deleted while the text was saved and no single image is
 * known. The error has no field name: the caller knows which text it sent.</p>
 */
public class ContentImageException extends ContentOperationException {
    private final List<String> rejected;

    public ContentImageException(ContentFailureCode code, String message, List<String> rejected) {
        super(code, message);
        this.rejected = List.copyOf(rejected);
    }

    public ContentImageException(
            ContentFailureCode code, String message, List<String> rejected, Throwable cause) {
        super(code, message, cause);
        this.rejected = List.copyOf(rejected);
    }

    public List<String> rejected() {
        return rejected;
    }
}
