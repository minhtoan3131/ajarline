package vn.io.ajarline.media.application;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaFieldError;
import vn.io.ajarline.media.contract.MediaLicense;
import vn.io.ajarline.media.contract.MediaMetadataInput;
import vn.io.ajarline.media.contract.MediaOperationException;

/**
 * Normalizes and validates the information of an image.
 *
 * <p>It is the only owner of the license rule: a license other than OWN needs
 * a credit and an https source URL. It reports all problems in one failure.</p>
 */
@Component
public class MediaMetadataPolicy {
    private static final int ALT_MAX_LENGTH = 300;
    private static final int CREDIT_MAX_LENGTH = 300;
    private static final int SOURCE_URL_MAX_LENGTH = 2048;
    private static final int NOTE_MAX_LENGTH = 2000;

    /**
     * Returns the input with trimmed values. An empty value becomes null.
     *
     * @throws MediaOperationException with VALIDATION_FAILED and one error for each wrong field
     */
    public MediaMetadataInput normalize(MediaMetadataInput input) {
        List<MediaFieldError> errors = new ArrayList<>();
        if (input == null) {
            errors.add(error("metadata", "REQUIRED", "Metadata is required."));
            throw failure(errors);
        }

        MediaLicense license = readLicense(blankToNull(input.license()), errors);
        String credit = blankToNull(input.credit());
        String sourceUrl = blankToNull(input.sourceUrl());
        String altDefault = blankToNull(input.altDefault());
        String note = blankToNull(input.note());

        checkLength(errors, "credit", credit, CREDIT_MAX_LENGTH);
        checkLength(errors, "altDefault", altDefault, ALT_MAX_LENGTH);
        checkLength(errors, "note", note, NOTE_MAX_LENGTH);
        checkSourceUrl(errors, sourceUrl);

        if (license != null && license.needsCredit()) {
            if (credit == null) {
                errors.add(error("credit", "REQUIRED", "Credit is required for this license."));
            }
            if (sourceUrl == null) {
                errors.add(error("sourceUrl", "REQUIRED", "Source URL is required for this license."));
            }
        }

        if (!errors.isEmpty()) {
            throw failure(errors);
        }
        return new MediaMetadataInput(license.name(), credit, sourceUrl, altDefault, note);
    }

    private MediaLicense readLicense(String value, List<MediaFieldError> errors) {
        if (value == null) {
            errors.add(error("license", "REQUIRED", "License is required."));
            return null;
        }
        return MediaLicense.parse(value).orElseGet(() -> {
            errors.add(error("license", "INVALID", "License is not one of the allowed values."));
            return null;
        });
    }

    private void checkSourceUrl(List<MediaFieldError> errors, String sourceUrl) {
        if (sourceUrl == null) {
            return;
        }
        if (length(sourceUrl) > SOURCE_URL_MAX_LENGTH) {
            errors.add(error("sourceUrl", "TOO_LONG",
                    "Source URL must not exceed " + SOURCE_URL_MAX_LENGTH + " characters."));
        } else if (!isHttpsUrl(sourceUrl)) {
            errors.add(error("sourceUrl", "INVALID", "Source URL must be an https URL."));
        }
    }

    private void checkLength(List<MediaFieldError> errors, String field, String value, int maximum) {
        if (value != null && length(value) > maximum) {
            errors.add(error(field, "TOO_LONG", field + " must not exceed " + maximum + " characters."));
        }
    }

    private boolean isHttpsUrl(String value) {
        try {
            URI uri = new URI(value);
            return "https".equalsIgnoreCase(uri.getScheme())
                    && uri.getHost() != null
                    && !uri.getHost().isBlank();
        } catch (URISyntaxException exception) {
            return false;
        }
    }

    private int length(String value) {
        return value.codePointCount(0, value.length());
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }

    private MediaFieldError error(String field, String code, String message) {
        return new MediaFieldError(field, code, message);
    }

    private MediaOperationException failure(List<MediaFieldError> errors) {
        return new MediaOperationException(
                MediaFailureCode.VALIDATION_FAILED, "One or more fields are invalid.", errors);
    }
}
