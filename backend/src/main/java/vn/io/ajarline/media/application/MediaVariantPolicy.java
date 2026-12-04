package vn.io.ajarline.media.application;

import java.util.List;
import java.util.TreeSet;
import org.springframework.stereotype.Component;
import vn.io.ajarline.media.contract.MediaKind;

/**
 * Decides which variants an image gets. Each policy version keeps its own rule,
 * so an old image can always rebuild the same list.
 */
@Component
public class MediaVariantPolicy {
    public static final String CURRENT = "v1";

    private static final List<Integer> V1_WIDTHS = List.of(480, 960, 1600);
    private static final int V1_MAX_WIDTH = 1600;
    private static final int V1_QUALITY = 82;

    public VariantPlan plan(MediaKind kind, int width) {
        return plan(CURRENT, kind, width);
    }

    /**
     * @throws IllegalArgumentException when the policy version is unknown
     */
    public VariantPlan plan(String variantPolicy, MediaKind kind, int width) {
        if (!CURRENT.equals(variantPolicy)) {
            throw new IllegalArgumentException("Unknown variant policy: " + variantPolicy);
        }
        if (kind == MediaKind.SVG) {
            return new VariantPlan(variantPolicy, List.of(), V1_QUALITY);
        }
        // A sorted set drops the duplicate when the image is exactly 1600 wide or wider.
        TreeSet<Integer> widths = new TreeSet<>();
        for (int candidate : V1_WIDTHS) {
            if (candidate < width) {
                widths.add(candidate);
            }
        }
        widths.add(Math.min(width, V1_MAX_WIDTH));
        return new VariantPlan(variantPolicy, List.copyOf(widths), V1_QUALITY);
    }
}
