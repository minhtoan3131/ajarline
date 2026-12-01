package vn.io.ajarline.retrieval.contract;

/**
 * Search cannot give a safe answer now. It is never the same as finding nothing.
 */
public class EvaluationUnavailableException extends RuntimeException {

    public EvaluationUnavailableException(Throwable cause) {
        super("Search is unavailable.", cause);
    }
}
