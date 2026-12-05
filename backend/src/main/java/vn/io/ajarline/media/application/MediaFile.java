package vn.io.ajarline.media.application;

import org.springframework.core.io.Resource;

/**
 * A public media file ready to be sent.
 *
 * @param content the bytes of the file
 * @param contentType the content type that goes with the file extension
 */
public record MediaFile(Resource content, String contentType) {
}
