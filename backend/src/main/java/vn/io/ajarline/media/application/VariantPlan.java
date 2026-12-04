package vn.io.ajarline.media.application;

import java.util.List;

/**
 * The variants of one image: the widths to make and the WebP quality.
 * The list is empty for an SVG.
 */
public record VariantPlan(String variantPolicy, List<Integer> widths, int quality) {

    private static final int PREFERRED_WIDTH = 960;

    public VariantPlan {
        widths = List.copyOf(widths);
    }

    /**
     * The width used for the {@code url} of an image: 960 when it exists, else the largest.
     */
    public int defaultWidth() {
        if (widths.isEmpty()) {
            throw new IllegalStateException("An image without variants has no default width.");
        }
        return widths.contains(PREFERRED_WIDTH) ? PREFERRED_WIDTH : widths.getLast();
    }
}
