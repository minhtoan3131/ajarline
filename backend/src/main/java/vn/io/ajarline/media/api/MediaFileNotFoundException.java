package vn.io.ajarline.media.api;

/**
 * Signals that the requested media file is not served.
 */
class MediaFileNotFoundException extends RuntimeException {

    MediaFileNotFoundException() {
        super("The media file was not found.", null, false, false);
    }
}
