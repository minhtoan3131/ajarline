package vn.io.ajarline.media.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaOperationException;

class MediaImagePolicyTest {

    private final MediaImagePolicy policy = new MediaImagePolicy();

    @ParameterizedTest(name = "[{index}] {0}x{1} is accepted")
    @CsvSource({"1,1", "8000,5000", "12000,3333", "3333,12000", "6324,6324"})
    void checkDimensions_ShouldAccept_WhenImageIsOnOrUnderTheLimits(int width, int height) {
        assertThatCode(() -> policy.checkDimensions(width, height)).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "[{index}] {0}x{1} is rejected")
    @CsvSource({"8001,5000", "12001,1", "1,12001", "7000,7000", "20000,20000"})
    void checkDimensions_ShouldReject_WhenImageIsOverTheLimits(int width, int height) {
        assertThatThrownBy(() -> policy.checkDimensions(width, height))
                .isInstanceOfSatisfying(MediaOperationException.class,
                        failure -> assertThat(failure.code())
                                .isEqualTo(MediaFailureCode.IMAGE_TOO_LARGE_DIMENSIONS));
    }

    @ParameterizedTest(name = "[{index}] {0}x{1} is unreadable")
    @CsvSource({"0,10", "10,0", "-1,10"})
    void checkDimensions_ShouldReportUnreadable_WhenASideIsNotPositive(int width, int height) {
        assertThatThrownBy(() -> policy.checkDimensions(width, height))
                .isInstanceOfSatisfying(MediaOperationException.class,
                        failure -> assertThat(failure.code()).isEqualTo(MediaFailureCode.IMAGE_UNREADABLE));
    }
}
