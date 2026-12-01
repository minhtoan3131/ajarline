package vn.io.ajarline.retrieval.contract;

import java.util.List;

/**
 * Tells evaluation which values of the retrieval config differ from the built-in set. It
 * shows the values as text, so evaluation does not need the config type.
 */
public interface EvaluationConfigInfo {

    /**
     * Returns the changed values sorted by field. The list is empty when the run uses the
     * built-in set.
     */
    List<ConfigChange> changes();
}
