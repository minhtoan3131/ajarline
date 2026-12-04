package vn.io.ajarline.media.contract;

import java.util.List;
import java.util.Objects;

/**
 * Reports a business failure of a media operation as a stable failure code.
 */
public class MediaOperationException extends RuntimeException {
    private final MediaFailureCode code;
    private final List<MediaFieldError> errors;

    public MediaOperationException(MediaFailureCode code, String message) {
        this(code, message, List.of());
    }

    public MediaOperationException(MediaFailureCode code, String message, List<MediaFieldError> errors) {
        super(message);
        this.code = Objects.requireNonNull(code, "code");
        this.errors = List.copyOf(errors);
    }

    public MediaOperationException(MediaFailureCode code, String message, Throwable cause) {
        super(message, cause);
        this.code = Objects.requireNonNull(code, "code");
        this.errors = List.of();
    }

    public MediaFailureCode code() {
        return code;
    }

    public List<MediaFieldError> errors() {
        return errors;
    }
}
