package vn.io.ajarline.retrieval.application;

import org.springframework.stereotype.Service;
import vn.io.ajarline.retrieval.contract.ConfigChange;
import vn.io.ajarline.retrieval.contract.EvaluationConfigInfo;

import java.util.List;

/**
 * Tells evaluation which config values the process changed.
 */
@Service
public class EvaluationConfigInfoService implements EvaluationConfigInfo {

    private final CandidateConfigLoader loader;

    EvaluationConfigInfoService(CandidateConfigLoader loader) {
        this.loader = loader;
    }

    @Override
    public List<ConfigChange> changes() {
        return loader.override().changes();
    }
}
