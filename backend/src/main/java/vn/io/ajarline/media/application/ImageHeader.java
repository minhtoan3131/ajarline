package vn.io.ajarline.media.application;

/**
 * The size and the EXIF orientation of a raster image, read from the file header.
 *
 * <p>An orientation outside 1 to 8 is treated as 1, because many files have no valid value.</p>
 */
public record ImageHeader(int width, int height, int orientation) {

    public ImageHeader {
        if (orientation < 1 || orientation > 8) {
            orientation = 1;
        }
    }

    /**
     * Returns the header of the image after it is turned upright.
     * Orientation 5 to 8 turns the image by 90 degrees, so width and height swap.
     */
    public ImageHeader upright() {
        if (orientation >= 5) {
            return new ImageHeader(height, width, 1);
        }
        return new ImageHeader(width, height, 1);
    }
}
