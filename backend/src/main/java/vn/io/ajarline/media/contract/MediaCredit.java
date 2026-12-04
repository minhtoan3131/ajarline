package vn.io.ajarline.media.contract;

/**
 * The credit text of an image and the page of its source. The URL can be null.
 */
public record MediaCredit(String text, String url) {
}
