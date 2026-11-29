package vn.io.ajarline.content.contract;

import java.util.Collection;

/**
 * Records that derived data must be built for new content revisions.
 *
 * <p>Content defines this port and calls it after every revision change. The request is
 * part of the content change, so both commit or roll back together.</p>
 */
public interface ProjectionRequestPort {

    /**
     * Records one request for each target. An empty collection records nothing.
     * The call joins the transaction of the caller and fails when there is none.
     */
    void request(Collection<ProjectionTarget> targets);
}
