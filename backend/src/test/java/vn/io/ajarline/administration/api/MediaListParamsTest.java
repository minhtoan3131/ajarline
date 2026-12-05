package vn.io.ajarline.administration.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.io.ajarline.media.contract.MediaLicense;
import vn.io.ajarline.platform.web.ApiQueryException;

class MediaListParamsTest {

    @Test
    void parse_ShouldUseDefaults_WhenNoValueIsGiven() {
        MediaListParams params = MediaListParams.parse(null, null, null, null);

        assertThat(params.licenses()).isEmpty();
        assertThat(params.q()).isNull();
        assertThat(params.page()).isZero();
        assertThat(params.pageSize()).isEqualTo(24);
    }

    @Test
    void parse_ShouldReadLicensesAndTrimNames_WhenListIsValid() {
        MediaListParams params = MediaListParams.parse(" OWN , CC0 ", null, null, null);

        assertThat(params.licenses()).containsExactlyInAnyOrder(MediaLicense.OWN, MediaLicense.CC0);
        assertThat(params.toQuery().licenses()).containsExactlyInAnyOrder(MediaLicense.OWN, MediaLicense.CC0);
    }

    @ParameterizedTest(name = "[{index}] licenses \"{0}\" is refused")
    @ValueSource(strings = {"", "own", "OWN,OWN", "OWN,", ",OWN", "OWN,,CC0", "NOPE", "OWN CC0"})
    void parse_ShouldRejectLicenses_WhenListIsNotKnownNamesWithoutRepeats(String licenses) {
        assertThatThrownBy(() -> MediaListParams.parse(licenses, null, null, null))
                .isInstanceOfSatisfying(ApiQueryException.class,
                        exception -> assertThat(exception.code()).isEqualTo("INVALID_REQUEST"));
    }

    @Test
    void parse_ShouldTrimText_WhenTextIsGiven() {
        assertThat(MediaListParams.parse(null, "  lamp ", null, null).q()).isEqualTo("lamp");
        assertThat(MediaListParams.parse(null, "x".repeat(300), null, null).q()).hasSize(300);
    }

    @ParameterizedTest(name = "[{index}] q of {0} characters is refused")
    @ValueSource(ints = {0, 3, 301})
    void parse_ShouldRejectText_WhenItIsBlankOrTooLong(int length) {
        String q = length == 3 ? "   " : "x".repeat(length);

        assertThatThrownBy(() -> MediaListParams.parse(null, q, null, null))
                .isInstanceOfSatisfying(ApiQueryException.class,
                        exception -> assertThat(exception.code()).isEqualTo("INVALID_REQUEST"));
    }

    @Test
    void parse_ShouldReadPaging_WhenValuesAreInRange() {
        MediaListParams params = MediaListParams.parse(null, null, "2", "100");

        assertThat(params.page()).isEqualTo(2);
        assertThat(params.pageSize()).isEqualTo(100);
    }

    @ParameterizedTest(name = "[{index}] page \"{0}\" is refused")
    @ValueSource(strings = {"-1", "x", "1.5", ""})
    void parse_ShouldRejectPage_WhenItIsNotAnIntegerOfAtLeastZero(String page) {
        assertThatThrownBy(() -> MediaListParams.parse(null, null, page, null))
                .isInstanceOfSatisfying(ApiQueryException.class,
                        exception -> assertThat(exception.code()).isEqualTo("INVALID_PAGE"));
    }

    @ParameterizedTest(name = "[{index}] pageSize \"{0}\" is refused")
    @ValueSource(strings = {"0", "101", "x", ""})
    void parse_ShouldRejectPageSize_WhenItIsNotFromOneToOneHundred(String pageSize) {
        assertThatThrownBy(() -> MediaListParams.parse(null, null, null, pageSize))
                .isInstanceOfSatisfying(ApiQueryException.class,
                        exception -> assertThat(exception.code()).isEqualTo("INVALID_PAGE_SIZE"));
    }
}
