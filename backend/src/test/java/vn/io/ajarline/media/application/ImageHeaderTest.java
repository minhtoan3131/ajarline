package vn.io.ajarline.media.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ImageHeaderTest {

    @ParameterizedTest(name = "[{index}] orientation {0} gives {1}x{2}")
    @CsvSource({"1,400,300", "2,400,300", "3,400,300", "4,400,300",
            "5,300,400", "6,300,400", "7,300,400", "8,300,400"})
    void upright_ShouldSwapSides_WhenOrientationTurnsTheImageByNinetyDegrees(
            int orientation, int expectedWidth, int expectedHeight) {
        ImageHeader upright = new ImageHeader(400, 300, orientation).upright();

        assertThat(upright.width()).isEqualTo(expectedWidth);
        assertThat(upright.height()).isEqualTo(expectedHeight);
        assertThat(upright.orientation()).isEqualTo(1);
    }

    @ParameterizedTest(name = "[{index}] orientation {0} counts as 1")
    @CsvSource({"0", "9", "-3"})
    void constructor_ShouldUseOrientationOne_WhenValueIsOutsideOneToEight(int orientation) {
        assertThat(new ImageHeader(400, 300, orientation).orientation()).isEqualTo(1);
    }
}
