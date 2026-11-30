package vn.io.ajarline.retrieval.application;

/**
 * One search branch cannot run now. This is not the same as a branch that finds
 * nothing.
 */
class BranchUnavailableException extends RuntimeException {

    static final String MODEL_UNAVAILABLE = "MODEL_UNAVAILABLE";

    private final String reason;

    private BranchUnavailableException(String reason, Throwable cause) {
        super("A search branch is unavailable. Reason: " + reason, cause);
        this.reason = reason;
    }

    static BranchUnavailableException modelUnavailable() {
        return new BranchUnavailableException(MODEL_UNAVAILABLE, null);
    }

    static BranchUnavailableException causedBy(RuntimeException cause) {
        return new BranchUnavailableException(cause.getClass().getSimpleName(), cause);
    }

    /** {@value #MODEL_UNAVAILABLE} or the type name of the cause. */
    String reason() {
        return reason;
    }
}
