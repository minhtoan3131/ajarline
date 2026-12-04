package vn.io.ajarline.media.contract;

/**
 * The result of an upload. {@code created} is false when the same image was already in the library.
 */
public record MediaUploadResult(MediaView view, boolean created) {
}
