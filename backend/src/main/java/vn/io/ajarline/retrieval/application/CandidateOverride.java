package vn.io.ajarline.retrieval.application;

import vn.io.ajarline.retrieval.contract.ConfigChange;
import vn.io.ajarline.retrieval.model.RetrievalConfig;

import java.util.List;

/**
 * The config that the process uses, and what differs from the built-in set.
 *
 * @param config the config after the file is applied
 * @param changes the values that differ, sorted by field; empty when no file is given
 */
record CandidateOverride(RetrievalConfig config, List<ConfigChange> changes) {

    CandidateOverride {
        changes = List.copyOf(changes);
    }
}
