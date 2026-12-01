package vn.io.ajarline.retrieval.contract;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The state of the search data after every projection job has ended.
 *
 * @param jobsByState the number of jobs for each state name, for the jobs of the revisions
 *                    that were requested
 */
public record ProjectionOutcome(
        Set<UUID> publicIds,
        int entityCount,
        int semanticReadyCount,
        Map<String, Long> jobsByState
) {

    public ProjectionOutcome {
        publicIds = Set.copyOf(publicIds);
        jobsByState = Map.copyOf(jobsByState);
    }
}
