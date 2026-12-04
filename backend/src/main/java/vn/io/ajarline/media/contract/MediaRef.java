package vn.io.ajarline.media.contract;

import java.util.UUID;

/**
 * What a page needs to show an image. It has no alt text: the alt belongs to the place of use.
 *
 * @param url the address for the src attribute
 * @param srcset the srcset value, or null for an SVG
 * @param width the width of the original, after rotation, to keep the aspect ratio
 * @param credit the credit, or null when the image has none
 */
public record MediaRef(UUID id, String url, String srcset, int width, int height, MediaCredit credit) {
}
