package vn.io.ajarline.media.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import vn.io.ajarline.media.contract.MediaKind;

class MediaVariantPolicyTest {

    private final MediaVariantPolicy policy = new MediaVariantPolicy();

    static Stream<Arguments> rasterWidths() {
        return Stream.of(
                Arguments.of(320, List.of(320)),
                Arguments.of(480, List.of(480)),
                Arguments.of(481, List.of(480, 481)),
                Arguments.of(960, List.of(480, 960)),
                Arguments.of(1200, List.of(480, 960, 1200)),
                Arguments.of(1600, List.of(480, 960, 1600)),
                Arguments.of(4000, List.of(480, 960, 1600)));
    }

    @ParameterizedTest(name = "[{index}] width {0} gives {1}")
    @MethodSource("rasterWidths")
    void plan_ShouldNeverEnlarge_WhenImageIsRaster(int width, List<Integer> expected) {
        VariantPlan plan = policy.plan(MediaKind.RASTER, width);

        assertThat(plan.widths()).isEqualTo(expected);
        assertThat(plan.variantPolicy()).isEqualTo("v1");
        assertThat(plan.quality()).isEqualTo(82);
    }

    @Test
    void plan_ShouldHaveNoVariant_WhenImageIsSvg() {
        assertThat(policy.plan(MediaKind.SVG, 120).widths()).isEmpty();
    }

    @Test
    void defaultWidth_ShouldPreferNineHundredSixty_WhenThatVariantExists() {
        assertThat(policy.plan(MediaKind.RASTER, 4000).defaultWidth()).isEqualTo(960);
        assertThat(policy.plan(MediaKind.RASTER, 700).defaultWidth()).isEqualTo(700);
    }

    @Test
    void plan_ShouldRejectPolicy_WhenVersionIsUnknown() {
        assertThatThrownBy(() -> policy.plan("v9", MediaKind.RASTER, 100))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
