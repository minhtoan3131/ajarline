package vn.io.ajarline.media.contract;

/**
 * Carries the values an Admin enters for one image.
 *
 * <p>The values are not valid until {@code MediaMetadataPolicy} has normalized them.
 * After that, {@code license} is the name of a {@link MediaLicense}.</p>
 */
public record MediaMetadataInput(
        String license,
        String credit,
        String sourceUrl,
        String altDefault,
        String note
) {

    /**
     * Returns the license as an enum. Use it only on normalized input.
     */
    public MediaLicense licenseValue() {
        return MediaLicense.valueOf(license);
    }
}
