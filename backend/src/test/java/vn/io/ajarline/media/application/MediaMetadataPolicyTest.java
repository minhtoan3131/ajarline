package vn.io.ajarline.media.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaFieldError;
import vn.io.ajarline.media.contract.MediaMetadataInput;
import vn.io.ajarline.media.contract.MediaOperationException;

class MediaMetadataPolicyTest {

    private static final String HTTPS_URL = "https://example.com/photo";

    private final MediaMetadataPolicy policy = new MediaMetadataPolicy();

    @Test
    void normalize_ShouldTrimValuesAndTurnEmptyIntoNull_WhenValuesHaveSpaces() {
        MediaMetadataInput result = policy.normalize(
                new MediaMetadataInput(" OWN ", "  ", "", "  A lamp  ", "   "));

        assertThat(result).isEqualTo(new MediaMetadataInput("OWN", null, null, "A lamp", null));
    }

    @Test
    void normalize_ShouldAcceptOwnLicense_WhenCreditAndSourceAreMissing() {
        MediaMetadataInput result = policy.normalize(new MediaMetadataInput("OWN", null, null, null, null));

        assertThat(result.licenseValue().needsCredit()).isFalse();
    }

    @ParameterizedTest(name = "[{index}] {0} needs credit and source")
    @ValueSource(strings = {"CC0", "UNSPLASH", "CC_BY", "CC_BY_SA", "PERMISSION"})
    void normalize_ShouldRequireCreditAndSource_WhenLicenseIsNotOwn(String license) {
        assertThatThrownBy(() -> policy.normalize(new MediaMetadataInput(license, null, null, null, null)))
                .isInstanceOfSatisfying(MediaOperationException.class, failure -> {
                    assertThat(failure.code()).isEqualTo(MediaFailureCode.VALIDATION_FAILED);
                    assertThat(fields(failure)).containsExactlyInAnyOrder("credit", "sourceUrl");
                });
    }

    @ParameterizedTest(name = "[{index}] rejects license \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "own", "GPL", "CC BY"})
    void normalize_ShouldRejectLicense_WhenLicenseIsMissingOrUnknown(String license) {
        assertThatThrownBy(() -> policy.normalize(new MediaMetadataInput(license, null, null, null, null)))
                .isInstanceOfSatisfying(MediaOperationException.class,
                        failure -> assertThat(fields(failure)).containsExactly("license"));
    }

    @ParameterizedTest(name = "[{index}] rejects source URL \"{0}\"")
    @ValueSource(strings = {"http://example.com/a", "ftp://example.com/a", "not a url", "https://", "example.com"})
    void normalize_ShouldRejectSourceUrl_WhenItIsNotAnHttpsUrl(String sourceUrl) {
        assertThatThrownBy(() -> policy.normalize(new MediaMetadataInput("OWN", null, sourceUrl, null, null)))
                .isInstanceOfSatisfying(MediaOperationException.class,
                        failure -> assertThat(fields(failure)).containsExactly("sourceUrl"));
    }

    @Test
    void normalize_ShouldAcceptTextsOfMaximumLength_WhenValuesAreOnTheLimit() {
        MediaMetadataInput result = policy.normalize(new MediaMetadataInput(
                "CC0", "c".repeat(300), HTTPS_URL, "a".repeat(300), "n".repeat(2000)));

        assertThat(result.credit()).hasSize(300);
        assertThat(result.altDefault()).hasSize(300);
        assertThat(result.note()).hasSize(2000);
    }

    @Test
    void normalize_ShouldRejectTexts_WhenValuesAreOneOverTheLimit() {
        MediaMetadataInput input = new MediaMetadataInput(
                "CC0", "c".repeat(301), HTTPS_URL, "a".repeat(301), "n".repeat(2001));

        assertThatThrownBy(() -> policy.normalize(input))
                .isInstanceOfSatisfying(MediaOperationException.class, failure ->
                        assertThat(fields(failure)).containsExactlyInAnyOrder("credit", "altDefault", "note"));
    }

    @Test
    void normalize_ShouldReportEveryWrongField_WhenSeveralFieldsAreWrong() {
        MediaMetadataInput input = new MediaMetadataInput("UNSPLASH", null, "http://x.com", "a".repeat(301), null);

        assertThatThrownBy(() -> policy.normalize(input))
                .isInstanceOfSatisfying(MediaOperationException.class, failure ->
                        assertThat(fields(failure)).containsExactlyInAnyOrder("altDefault", "sourceUrl", "credit"));
    }

    @Test
    void normalize_ShouldRejectInput_WhenInputIsNull() {
        assertThatThrownBy(() -> policy.normalize(null)).isInstanceOf(MediaOperationException.class);
    }

    private List<String> fields(MediaOperationException failure) {
        return failure.errors().stream().map(MediaFieldError::field).toList();
    }
}
