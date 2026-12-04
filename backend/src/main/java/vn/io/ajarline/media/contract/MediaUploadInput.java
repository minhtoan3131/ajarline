package vn.io.ajarline.media.contract;

import java.io.InputStream;

/**
 * Carries an uploaded file and its information. The metadata is not valid until the media
 * capability has normalized it.
 */
public record MediaUploadInput(InputStream file, MediaMetadataInput metadata) {
}
