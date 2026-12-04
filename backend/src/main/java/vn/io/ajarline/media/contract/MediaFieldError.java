package vn.io.ajarline.media.contract;

/**
 * One problem found in a field, or in an SVG element or attribute.
 */
public record MediaFieldError(String field, String code, String message) {
}
