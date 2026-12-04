package vn.io.ajarline.media.application;

import vn.io.ajarline.media.contract.MediaKind;

/**
 * One of the four image types the library accepts.
 */
public record DetectedMediaType(MediaKind kind, String mime, String extension) {
    public static final DetectedMediaType JPEG = new DetectedMediaType(MediaKind.RASTER, "image/jpeg", "jpg");
    public static final DetectedMediaType PNG = new DetectedMediaType(MediaKind.RASTER, "image/png", "png");
    public static final DetectedMediaType WEBP = new DetectedMediaType(MediaKind.RASTER, "image/webp", "webp");
    public static final DetectedMediaType SVG = new DetectedMediaType(MediaKind.SVG, "image/svg+xml", "svg");
}
