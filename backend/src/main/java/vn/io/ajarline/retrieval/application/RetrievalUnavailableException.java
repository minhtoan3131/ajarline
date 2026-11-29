package vn.io.ajarline.retrieval.application;

/**
 * Search cannot give a safe answer now. This is never the same as finding nothing.
 */
public class RetrievalUnavailableException extends RuntimeException {

    RetrievalUnavailableException(Throwable cause) {
        super("Retrieval is unavailable.", cause);
    }
}
