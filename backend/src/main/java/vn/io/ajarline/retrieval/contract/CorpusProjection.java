package vn.io.ajarline.retrieval.contract;

import java.time.Duration;

/**
 * Builds the search data of all public content and waits until it is built.
 */
public interface CorpusProjection {

    /**
     * Asks for the search data of every public item, then waits until no job is open.
     * A job that failed does not stop the wait. It shows in the outcome.
     *
     * @throws ProjectionTimeoutException when a job is still open after the timeout
     */
    ProjectionOutcome projectAndAwait(Duration timeout);
}
