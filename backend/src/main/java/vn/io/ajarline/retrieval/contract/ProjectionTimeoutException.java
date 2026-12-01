package vn.io.ajarline.retrieval.contract;

import java.util.Map;
import java.util.TreeMap;

/**
 * Some projection jobs were still open when the time to wait ended.
 */
public class ProjectionTimeoutException extends RuntimeException {

    private final Map<String, Long> jobsByState;

    public ProjectionTimeoutException(Map<String, Long> jobsByState) {
        super("Projection jobs did not end in time. Jobs by state: "
                + new TreeMap<>(jobsByState));
        this.jobsByState = Map.copyOf(jobsByState);
    }

    public Map<String, Long> jobsByState() {
        return jobsByState;
    }
}
