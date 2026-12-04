package vn.io.ajarline.media.application;

/**
 * Reads and resizes raster images. SVG files never go through it.
 */
public interface MediaImageProcessor {

    /**
     * Reads the size and the orientation from the file header, without decoding the image.
     *
     * @throws vn.io.ajarline.media.contract.MediaOperationException with IMAGE_UNREADABLE when the header cannot be read,
     *         or IMAGE_PROCESSING_FAILED when the tool cannot run
     */
    ImageHeader readHeader(java.nio.file.Path file);

    /**
     * Makes one WebP file for each width of the plan. The result files are placed next to the
     * source, so closing the source deletes them.
     *
     * @throws vn.io.ajarline.media.contract.MediaOperationException with IMAGE_UNREADABLE when the image is damaged,
     *         or IMAGE_PROCESSING_FAILED when the tool cannot run or takes too long
     */
    java.util.List<GeneratedVariant> generateVariants(TempMediaFile source, VariantPlan plan);
}
