package vn.io.ajarline.media.contract;

import java.util.Optional;

public enum MediaLicense {
    OWN,
    CC0,
    UNSPLASH,
    CC_BY,
    CC_BY_SA,
    PERMISSION;

    /**
     * Tells whether an image with this license must show a credit and a source URL.
     */
    public boolean needsCredit() {
        return this != OWN;
    }

    /**
     * Finds a license by its exact upper case name.
     */
    public static Optional<MediaLicense> parse(String value) {
        for (MediaLicense license : values()) {
            if (license.name().equals(value)) {
                return Optional.of(license);
            }
        }
        return Optional.empty();
    }
}
