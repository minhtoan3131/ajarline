package vn.io.ajarline.learning.contract;

import java.util.UUID;

/**
 * Reads the own overview text of a Series or Module. It never returns the text of a
 * parent or a child. Every method must run inside the transaction of the caller.
 */
public interface LearningOverviewReader {

    /**
     * @return the overview as Markdown; null when a draft has none
     * @throws IllegalStateException when no Series has this id
     */
    String seriesOverviewOf(UUID seriesId);

    /**
     * @return the overview as Markdown; null when a draft has none
     * @throws IllegalStateException when no Module has this id
     */
    String moduleOverviewOf(UUID moduleId);
}
