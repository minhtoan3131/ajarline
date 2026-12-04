package vn.io.ajarline.media.application;

import org.springframework.stereotype.Component;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaOperationException;

/**
 * Limits the size of a raster image. The check uses the size read from the file header,
 * so it runs before the image is decoded.
 */
@Component
public class MediaImagePolicy {
    static final long MAX_PIXELS = 40_000_000L;
    static final int MAX_SIDE = 12_000;

    /**
     * @throws MediaOperationException with IMAGE_UNREADABLE when a side is not positive,
     *         or IMAGE_TOO_LARGE_DIMENSIONS when the image is over the limits
     */
    public void checkDimensions(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new MediaOperationException(
                    MediaFailureCode.IMAGE_UNREADABLE, "The image size is not valid.");
        }
        // Multiply as long: two int sides can overflow an int.
        if (width > MAX_SIDE || height > MAX_SIDE || (long) width * height > MAX_PIXELS) {
            throw new MediaOperationException(
                    MediaFailureCode.IMAGE_TOO_LARGE_DIMENSIONS,
                    "The image must be at most 40 megapixels and 12000 pixels on each side.");
        }
    }
}
