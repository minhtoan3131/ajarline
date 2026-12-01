package vn.io.ajarline.learning.contract;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Reads where public items sit in the learning hierarchy. Every method must run inside
 * the transaction of the caller. It takes no lock.
 */
public interface LearningPositionReader {

    /**
     * Returns an entry for each public Series, for each public Module of a public Series
     * and for each public Article of a public Module. Any other id has no entry.
     *
     * @param ids content ids of any type
     */
    Map<UUID, LearningPosition> publicPositionsOf(Collection<UUID> ids);
}
