package vn.io.ajarline.media.contract;

public interface MediaUploader {

    /**
     * Checks, processes and stores an image.
     *
     * <p>When the same file is already in the library, the existing image is returned
     * unchanged and the new metadata is ignored.</p>
     *
     * @throws MediaOperationException when the metadata or the file is not valid
     */
    MediaUploadResult upload(MediaUploadInput input);
}
