package vn.io.ajarline.evaluation.model;

/**
 * The dataset breaks a rule. The message has the case id and the field, never the query text.
 */
public class DatasetException extends RuntimeException {

    private final String caseId;
    private final String field;

    /**
     * @param caseId null when the problem is not in one case
     */
    public DatasetException(String caseId, String field, String reason) {
        super("Invalid " + (caseId == null ? "dataset" : "case " + caseId)
                + ", field " + field + ": " + reason + ".");
        this.caseId = caseId;
        this.field = field;
    }

    public String caseId() {
        return caseId;
    }

    public String field() {
        return field;
    }
}
