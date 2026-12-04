package vn.io.ajarline.media.application;

import java.nio.file.Path;

/**
 * A WebP file made for one width. It has no metadata and is already turned upright.
 */
public record GeneratedVariant(int width, Path path) {
}
