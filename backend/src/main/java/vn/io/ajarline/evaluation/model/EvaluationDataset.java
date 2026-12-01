package vn.io.ajarline.evaluation.model;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * All cases of one run. The revision goes up each time a judgment changes.
 *
 * @param corpusChecksum the checksum of the snapshot that the judgments were written on
 */
public record EvaluationDataset(int revision, String corpusChecksum, List<EvaluationCase> cases) {

    private static final Pattern CHECKSUM = Pattern.compile("[0-9a-f]{64}");

    public EvaluationDataset {
        if (revision < 1) {
            throw new DatasetException(null, "datasetRevision", "must be 1 or more");
        }
        if (corpusChecksum == null || !CHECKSUM.matcher(corpusChecksum).matches()) {
            throw new DatasetException(null, "corpusChecksum",
                    "must be 64 lowercase hex characters");
        }
        if (cases == null || cases.isEmpty()) {
            throw new DatasetException(null, "cases", "needs at least one case");
        }
        Set<String> ids = new HashSet<>();
        for (EvaluationCase evaluationCase : cases) {
            if (!ids.add(evaluationCase.id())) {
                throw new DatasetException(evaluationCase.id(), "id",
                        "is used by more than one case");
            }
        }
        cases = cases.stream().sorted(Comparator.comparing(EvaluationCase::id)).toList();
    }
}
