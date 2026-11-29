package vn.io.ajarline.support;

import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.retrieval.application.ProjectionWorker;

/**
 * Runs the projection worker by hand, so a test can search real search data.
 */
public final class ProjectionRunner {

    private static final int MAX_RUNS = 100;

    private ProjectionRunner() {
    }

    /**
     * Runs the worker until no job is open.
     *
     * @throws IllegalStateException when a job failed or is still open after many runs
     */
    public static void runAll(ProjectionWorker worker, JdbcTemplate jdbc) {
        for (int run = 0; run < MAX_RUNS && count(jdbc, "PENDING") > 0; run++) {
            worker.runOnce();
        }
        long unfinished = count(jdbc, "PENDING") + count(jdbc, "RUNNING") + count(jdbc, "FAILED");
        if (unfinished > 0) {
            throw new IllegalStateException(unfinished + " projection jobs did not finish.");
        }
    }

    private static long count(JdbcTemplate jdbc, String state) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM retrieval_projection_job WHERE state = ?",
                Long.class, state);
    }
}
