package vn.io.ajarline.evaluation.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import vn.io.ajarline.evaluation.model.DatasetSplit;
import vn.io.ajarline.retrieval.contract.SearchPolicy;

import java.nio.file.Path;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Settings of one evaluation run. No value has a default in code: the environment must say
 * what the run does.
 *
 * @param corpusChecksumFile the file with the checksum of the snapshot that was loaded
 * @param policies the policies to compare, in the order of the report
 * @param sourceCommit the commit of the code that runs (written in the report)
 * @param repeatCheck whether to run every case twice and compare the ids
 * @param split which cases the run uses
 */
@ConfigurationProperties("ajarline.evaluation")
public record EvaluationProperties(
        Path datasetPath,
        Path corpusChecksumFile,
        List<SearchPolicy> policies,
        Path reportDirectory,
        Duration projectionTimeout,
        Boolean repeatCheck,
        String sourceCommit,
        DatasetSplit split
) {

    private static final Set<SearchPolicy> USE_MEANING = Set.of(
            SearchPolicy.S2, SearchPolicy.S3, SearchPolicy.S4, SearchPolicy.S5);

    public EvaluationProperties {
        if (datasetPath == null) {
            throw invalid("dataset-path", "is required");
        }
        if (corpusChecksumFile == null) {
            throw invalid("corpus-checksum-file", "is required");
        }
        if (policies == null || policies.isEmpty()
                || new HashSet<>(policies).size() != policies.size()) {
            throw invalid("policies", "must list at least one policy, each only once");
        }
        if (reportDirectory == null) {
            throw invalid("report-directory", "is required");
        }
        if (projectionTimeout == null || projectionTimeout.isZero() || projectionTimeout.isNegative()) {
            throw invalid("projection-timeout", "must be more than zero");
        }
        if (repeatCheck == null) {
            throw invalid("repeat-check", "must be true or false");
        }
        if (sourceCommit == null || sourceCommit.isBlank()) {
            throw invalid("source-commit", "is required");
        }
        if (split == null) {
            throw invalid("split", "must be ALL, TUNE or HOLDOUT");
        }
        policies = List.copyOf(policies);
    }

    /**
     * Whether the run needs the data for search by meaning, as S2 to S5 do.
     */
    public boolean usesMeaning() {
        return policies.stream().anyMatch(USE_MEANING::contains);
    }

    private static IllegalArgumentException invalid(String key, String rule) {
        return new IllegalArgumentException("ajarline.evaluation." + key + " " + rule + ".");
    }
}
