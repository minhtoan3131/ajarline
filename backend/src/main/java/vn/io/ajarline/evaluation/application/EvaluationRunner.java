package vn.io.ajarline.evaluation.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import vn.io.ajarline.evaluation.model.CaseRun;
import vn.io.ajarline.evaluation.model.CaseScore;
import vn.io.ajarline.evaluation.model.DatasetException;
import vn.io.ajarline.evaluation.model.EvaluationCase;
import vn.io.ajarline.evaluation.model.EvaluationDataset;
import vn.io.ajarline.evaluation.model.EvaluationMetrics;
import vn.io.ajarline.evaluation.model.EvaluationReport;
import vn.io.ajarline.evaluation.model.FamilyScore;
import vn.io.ajarline.evaluation.model.Judgment;
import vn.io.ajarline.evaluation.model.LatencySummary;
import vn.io.ajarline.evaluation.model.OverallScore;
import vn.io.ajarline.evaluation.model.QueryFamily;
import vn.io.ajarline.retrieval.contract.CorpusProjection;
import vn.io.ajarline.retrieval.contract.EvaluationConfigInfo;
import vn.io.ajarline.retrieval.contract.EvaluationResult;
import vn.io.ajarline.retrieval.contract.EvaluationSearch;
import vn.io.ajarline.retrieval.contract.EvaluationUnavailableException;
import vn.io.ajarline.retrieval.contract.ProjectionOutcome;
import vn.io.ajarline.retrieval.contract.ProjectionTimeoutException;
import vn.io.ajarline.retrieval.contract.SearchPolicy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Runs the evaluation once and ends the process with an exit code. It only connects the
 * steps. The search is run through {@link EvaluationSearch}, the same path that public
 * search uses, and the scores are computed by {@link EvaluationMetrics}.
 *
 * <p>No step is retried. A retry could hide the failure that a comparison must show.</p>
 */
@Component
@Profile("evaluation")
public class EvaluationRunner implements ApplicationRunner {

    static final int OK = 0;
    static final int DATASET_ERROR = 2;
    static final int CORPUS_ERROR = 3;
    static final int RETRIEVAL_ERROR = 4;
    static final int WRITE_ERROR = 5;
    static final int NOT_REPEATABLE = 6;

    private static final Logger LOG = LoggerFactory.getLogger(EvaluationRunner.class);

    private final EvaluationProperties properties;
    private final DatasetReader datasets;
    private final CorpusProjection projection;
    private final EvaluationSearch search;
    private final EvaluationConfigInfo configInfo;
    private final ReportWriter writer;
    private final Clock clock;

    public EvaluationRunner(
            EvaluationProperties properties,
            DatasetReader datasets,
            CorpusProjection projection,
            EvaluationSearch search,
            EvaluationConfigInfo configInfo,
            ReportWriter writer,
            Clock clock) {
        this.properties = properties;
        this.datasets = datasets;
        this.projection = projection;
        this.search = search;
        this.configInfo = configInfo;
        this.writer = writer;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        // The web server keeps the process alive, so the runner must end it. The exit starts
        // the shutdown hook of Spring, which closes the context.
        System.exit(evaluate());
    }

    /**
     * Runs the whole evaluation.
     *
     * @return the exit code. An unexpected exception is not caught: the application stops
     *         with exit code 1.
     */
    int evaluate() {
        try {
            return evaluateOnce();
        } catch (DatasetException failure) {
            LOG.error("The evaluation stopped. {}", failure.getMessage());
            return DATASET_ERROR;
        } catch (ProjectionTimeoutException | CorpusNotReadyException failure) {
            LOG.error("The evaluation stopped. {}", failure.getMessage());
            return CORPUS_ERROR;
        } catch (EvaluationUnavailableException failure) {
            LOG.error("The evaluation stopped. Search is unavailable.", failure);
            return RETRIEVAL_ERROR;
        } catch (UncheckedIOException failure) {
            LOG.error("The evaluation stopped. {}", failure.getMessage(), failure);
            return WRITE_ERROR;
        }
    }

    private int evaluateOnce() {
        EvaluationDataset full = datasets.read(properties.datasetPath());
        checkChecksum(full);
        // Only the cases of the split are checked and run.
        EvaluationDataset dataset = full.select(properties.split());

        ProjectionOutcome corpus = projection.projectAndAwait(properties.projectionTimeout());
        checkCorpus(corpus);
        checkJudgedContent(dataset, corpus.publicIds());

        List<CaseRun> runs = runAll(dataset);
        EvaluationReport.RepeatCheck repeat = EvaluationReport.RepeatCheck.NOT_RUN;
        List<String> differing = List.of();
        if (properties.repeatCheck()) {
            differing = differingRuns(runs, runAll(dataset));
            repeat = differing.isEmpty()
                    ? EvaluationReport.RepeatCheck.SAME
                    : EvaluationReport.RepeatCheck.DIFFERENT;
        }

        EvaluationReport report = buildReport(dataset, corpus, runs, repeat, differing);
        ReportWriter.ReportFiles files = writer.write(report, properties.reportDirectory());
        LOG.info("The report is written to {} and {}.", files.json(), files.markdown());

        return repeat == EvaluationReport.RepeatCheck.DIFFERENT ? NOT_REPEATABLE : OK;
    }

    // L3. The snapshot checksum file is the one that the load script checked before it loaded.
    private void checkChecksum(EvaluationDataset dataset) {
        String snapshot;
        try {
            // The file comes from shasum: "<checksum>  <file name>".
            snapshot = Files.readString(properties.corpusChecksumFile()).strip().split("\\s+")[0];
        } catch (IOException failure) {
            throw new DatasetException(null, "corpusChecksum",
                    "the snapshot checksum file cannot be read");
        }
        if (!snapshot.equals(dataset.corpusChecksum())) {
            throw new DatasetException(null, "corpusChecksum",
                    "is not the checksum of the snapshot");
        }
    }

    // L5.
    private void checkCorpus(ProjectionOutcome corpus) {
        List<String> problems = new ArrayList<>();
        long failed = corpus.jobsByState().getOrDefault("FAILED", 0L);
        long stale = corpus.jobsByState().getOrDefault("CANCELLED_STALE", 0L);
        if (failed > 0) {
            problems.add(failed + " projection jobs failed.");
        }
        if (stale > 0) {
            problems.add(stale + " projection jobs were cancelled as stale.");
        }
        if (corpus.entityCount() != corpus.publicIds().size()) {
            problems.add(corpus.entityCount() + " search entities exist for "
                    + corpus.publicIds().size() + " public items.");
        }
        if (properties.usesMeaning() && corpus.semanticReadyCount() != corpus.entityCount()) {
            problems.add("Search by meaning is ready for " + corpus.semanticReadyCount()
                    + " of " + corpus.entityCount()
                    + " entities. Check that the embedding model is available.");
        }
        if (!problems.isEmpty()) {
            throw new CorpusNotReadyException(problems);
        }
    }

    // L6. The set of public items is the one that search sees.
    private void checkJudgedContent(EvaluationDataset dataset, Set<UUID> publicIds) {
        List<String> unknown = new ArrayList<>();
        for (EvaluationCase evaluationCase : dataset.cases()) {
            for (Judgment judgment : evaluationCase.judgments()) {
                if (!publicIds.contains(judgment.contentId())) {
                    unknown.add(evaluationCase.id() + ": " + judgment.contentId());
                }
            }
        }
        if (!unknown.isEmpty()) {
            throw new DatasetException(null, "judgments",
                    "these contentIds are not in the corpus: " + String.join(", ", unknown));
        }
    }

    // L7. All policies of one case run next to each other, then the next case.
    private List<CaseRun> runAll(EvaluationDataset dataset) {
        List<CaseRun> runs = new ArrayList<>();
        for (EvaluationCase evaluationCase : dataset.cases()) {
            for (SearchPolicy policy : properties.policies()) {
                long start = System.nanoTime();
                EvaluationResult result =
                        search.run(evaluationCase.query(), evaluationCase.types(), policy);
                Duration latency = Duration.ofNanos(System.nanoTime() - start);
                runs.add(new CaseRun(evaluationCase, policy, result, latency));
            }
        }
        return runs;
    }

    // L11. Both lists have the same order, so the runs are compared by position.
    private static List<String> differingRuns(List<CaseRun> first, List<CaseRun> second) {
        List<String> differing = new ArrayList<>();
        for (int index = 0; index < first.size(); index++) {
            CaseRun a = first.get(index);
            CaseRun b = second.get(index);
            if (!a.result().ids().equals(b.result().ids())) {
                differing.add(a.evaluationCase().id() + " with " + a.policy());
            }
        }
        return differing;
    }

    private EvaluationReport buildReport(
            EvaluationDataset dataset,
            ProjectionOutcome corpus,
            List<CaseRun> runs,
            EvaluationReport.RepeatCheck repeat,
            List<String> differing) {
        List<CaseScore> scores = runs.stream().map(EvaluationMetrics::score).toList();

        List<FamilyScore> byFamily = new ArrayList<>();
        for (QueryFamily family : QueryFamily.values()) {
            for (SearchPolicy policy : properties.policies()) {
                List<CaseScore> group = scores.stream()
                        .filter(score -> score.family() == family && score.policy() == policy)
                        .toList();
                if (!group.isEmpty()) {
                    byFamily.add(new FamilyScore(family, policy, EvaluationMetrics.summarize(group)));
                }
            }
        }
        List<OverallScore> overall = properties.policies().stream()
                .map(policy -> new OverallScore(policy, EvaluationMetrics.summarize(
                        scores.stream().filter(score -> score.policy() == policy).toList())))
                .toList();

        // Q4.4: the rows are sorted here, so the order does not depend on the order of the policies.
        List<EvaluationReport.CaseResult> cases = scores.stream()
                .map(EvaluationReport.CaseResult::from)
                .sorted(Comparator.comparing(EvaluationReport.CaseResult::caseId)
                        .thenComparing(EvaluationReport.CaseResult::policy))
                .toList();

        List<EvaluationReport.OrderingViolation> violations = new ArrayList<>();
        List<EvaluationReport.DegradedCase> degraded = new ArrayList<>();
        for (CaseScore score : scores) {
            switch (score) {
                case CaseScore.Scored scored -> scored.orderingViolations().forEach(violation ->
                        violations.add(new EvaluationReport.OrderingViolation(
                                scored.caseId(), scored.policy(),
                                violation.before(), violation.after())));
                case CaseScore.Excluded excluded -> degraded.add(
                        new EvaluationReport.DegradedCase(
                                excluded.caseId(), excluded.policy(), excluded.reason()));
            }
        }

        List<String> warnings = new ArrayList<>();
        if (!differing.isEmpty()) {
            warnings.add("The ids of the two runs are different for: "
                    + String.join(", ", differing) + ".");
        }
        for (SearchPolicy policy : properties.policies()) {
            long count = degraded.stream().filter(item -> item.policy() == policy).count();
            if (count > 0) {
                warnings.add("Policy " + policy + ": " + count + " of " + dataset.cases().size()
                        + " cases were degraded. They are not in its scores.");
            }
        }

        EvaluationReport.Input input = new EvaluationReport.Input(
                dataset.revision(),
                dataset.corpusChecksum(),
                dataset.cases().size(),
                corpus.publicIds().size(),
                corpus.entityCount(),
                corpus.semanticReadyCount(),
                single(runs, EvaluationResult::modelRevision, "model revision"),
                properties.sourceCommit(),
                single(runs, EvaluationResult::configVersion, "config version"),
                single(runs, EvaluationResult::vocabularyVersion, "vocabulary version"),
                properties.policies(),
                properties.split(),
                configInfo.changes());

        List<LatencySummary> latency = properties.policies().stream()
                .map(policy -> LatencySummary.of(policy, runs.stream()
                        .filter(run -> run.policy() == policy)
                        .map(CaseRun::latency)
                        .toList()))
                .toList();
        EvaluationReport.RunInfo info = new EvaluationReport.RunInfo(
                clock.instant(),
                new EvaluationReport.Machine(
                        System.getProperty("os.name"),
                        System.getProperty("os.arch"),
                        Runtime.getRuntime().availableProcessors(),
                        System.getProperty("java.version")),
                latency);

        return new EvaluationReport(
                input, warnings, repeat, byFamily, overall, cases, violations, degraded, info);
    }

    // The run must see one value. A second value means the data changed during the run.
    private static <T> T single(
            List<CaseRun> runs, Function<EvaluationResult, T> field, String name) {
        Set<T> values = runs.stream()
                .map(run -> field.apply(run.result()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (values.size() > 1) {
            throw new IllegalStateException("The runs used more than one " + name + ": " + values);
        }
        return values.isEmpty() ? null : values.iterator().next();
    }
}
