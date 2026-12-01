package vn.io.ajarline.evaluation.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.evaluation.model.DatasetSplit;
import vn.io.ajarline.retrieval.contract.ConfigChange;
import vn.io.ajarline.retrieval.contract.CorpusProjection;
import vn.io.ajarline.retrieval.contract.EvaluationResult;
import vn.io.ajarline.retrieval.contract.EvaluationSearch;
import vn.io.ajarline.retrieval.contract.EvaluationUnavailableException;
import vn.io.ajarline.retrieval.contract.ProjectionOutcome;
import vn.io.ajarline.retrieval.contract.ProjectionTimeoutException;
import vn.io.ajarline.retrieval.contract.SearchPolicy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class EvaluationRunnerTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String CHECKSUM = "a".repeat(64);
    private static final UUID FIRST = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SECOND = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final List<SearchPolicy> POLICIES = List.of(SearchPolicy.S1, SearchPolicy.S5);

    private static final String DATASET = """
            datasetRevision: 4
            corpusChecksum: "%s"
            cases:
              - id: a-case
                query: alpha
                allowedResultTypes: [ARTICLE]
                category: exact
                judgments:
                  - {contentId: "%s", relevance: HIGHLY_RELEVANT}
                  - {contentId: "%s", relevance: ACCEPTABLE}
              - id: b-case
                query: nothing
                allowedResultTypes: [ARTICLE]
                category: no-result
                expectNoResult: true
                holdout: true
            """.formatted(CHECKSUM, FIRST, SECOND);

    private static final String TWO_EXACT_CASES = """
            datasetRevision: 4
            corpusChecksum: "%s"
            cases:
              - id: a-case
                query: alpha
                allowedResultTypes: [ARTICLE]
                category: exact
                judgments:
                  - {contentId: "%s", relevance: HIGHLY_RELEVANT}
                  - {contentId: "%s", relevance: ACCEPTABLE}
              - id: b-case
                query: beta
                allowedResultTypes: [ARTICLE]
                category: exact
                judgments:
                  - {contentId: "%s", relevance: HIGHLY_RELEVANT}
                  - {contentId: "%s", relevance: ACCEPTABLE}
            """.formatted(CHECKSUM, FIRST, SECOND, FIRST, SECOND);

    @TempDir
    Path directory;

    private DatasetSplit split = DatasetSplit.ALL;
    private List<ConfigChange> configChanges = List.of();

    @Test
    void evaluate_ShouldWriteTheReportAndReturnZero_WhenEverythingIsReady() throws IOException {
        StubEvaluationSearch search = new StubEvaluationSearch(EvaluationRunnerTest::goodAnswer);

        int exit = runner(search, readyCorpus(), false).evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.OK);
        assertThat(search.calls).isEqualTo(4);
        JsonNode report = readReport();
        assertThat(report.get("input").get("datasetRevision").asInt()).isEqualTo(4);
        assertThat(report.get("input").get("sourceCommit").asString()).isEqualTo("test-commit");
        assertThat(report.get("input").get("configVersion").asString()).isEqualTo("m1-test");
        assertThat(report.get("repeatCheck").asString()).isEqualTo("NOT_RUN");
        assertThat(report.get("input").get("split").asString()).isEqualTo("ALL");
        assertThat(report.get("input").get("caseCount").asInt()).isEqualTo(2);
        assertThat(report.get("input").get("configChanges").size()).isZero();
        assertThat(report.get("degradedCases").size()).isZero();
        assertThat(overall(report, "S1").get("summary").get("ndcg").asDouble()).isEqualTo(1.0);
    }

    @Test
    void evaluate_ShouldKeepTheDegradedCasesOutOfTheScores_WhenAPolicyFallsBack() throws IOException {
        StubEvaluationSearch search = new StubEvaluationSearch((call, query, policy) ->
                policy == SearchPolicy.S5
                        ? result(List.of(SECOND), SearchPolicy.S1, true)
                        : goodAnswer(call, query, policy));

        int exit = runner(search, readyCorpus(), false).evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.OK);
        JsonNode report = readReport();
        assertThat(report.get("degradedCases").size()).isEqualTo(2);
        JsonNode s5 = overall(report, "S5").get("summary");
        assertThat(s5.get("excluded").asInt()).isEqualTo(2);
        assertThat(s5.get("ndcg").isNull()).isTrue();
        assertThat(overall(report, "S1").get("summary").get("ndcg").asDouble()).isEqualTo(1.0);
        assertThat(report.get("warnings").get(0).asString()).contains("Policy S5");
    }

    @Test
    void evaluate_ShouldStopBeforeRetrieval_WhenTheChecksumIsNotTheSnapshotChecksum() throws IOException {
        StubEvaluationSearch search = new StubEvaluationSearch(EvaluationRunnerTest::goodAnswer);
        StubCorpusProjection corpus = readyCorpus();
        EvaluationRunner runner = runner(search, corpus, false);
        Files.writeString(directory.resolve("corpus.sql.sha256"), "b".repeat(64) + "  corpus.sql\n");

        int exit = runner.evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.DATASET_ERROR);
        assertThat(corpus.calls).isZero();
        assertThat(search.calls).isZero();
    }

    @Test
    void evaluate_ShouldStopBeforeRetrieval_WhenTheDatasetIsInvalid() throws IOException {
        StubEvaluationSearch search = new StubEvaluationSearch(EvaluationRunnerTest::goodAnswer);
        StubCorpusProjection corpus = readyCorpus();
        EvaluationRunner runner = runner(search, corpus, false);
        Files.writeString(directory.resolve("cases.yaml"), DATASET.replace("category: exact", "category: nope"));

        int exit = runner.evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.DATASET_ERROR);
        assertThat(corpus.calls).isZero();
        assertThat(search.calls).isZero();
    }

    @Test
    void evaluate_ShouldStopBeforeSearch_WhenAJudgedContentIsNotInTheCorpus() {
        StubEvaluationSearch search = new StubEvaluationSearch(EvaluationRunnerTest::goodAnswer);
        StubCorpusProjection corpus = new StubCorpusProjection(
                () -> new ProjectionOutcome(Set.of(FIRST), 1, 1, Map.of("COMPLETED", 1L)));

        int exit = runner(search, corpus, false).evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.DATASET_ERROR);
        assertThat(search.calls).isZero();
    }

    @Test
    void evaluate_ShouldStopBeforeSearch_WhenAnEntityIsMissing() {
        StubEvaluationSearch search = new StubEvaluationSearch(EvaluationRunnerTest::goodAnswer);
        StubCorpusProjection corpus = new StubCorpusProjection(
                () -> new ProjectionOutcome(Set.of(FIRST, SECOND), 1, 1, Map.of("COMPLETED", 2L)));

        int exit = runner(search, corpus, false).evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.CORPUS_ERROR);
        assertThat(search.calls).isZero();
    }

    @Test
    void evaluate_ShouldStopBeforeSearch_WhenAProjectionJobFailed() {
        StubEvaluationSearch search = new StubEvaluationSearch(EvaluationRunnerTest::goodAnswer);
        StubCorpusProjection corpus = new StubCorpusProjection(() -> new ProjectionOutcome(
                Set.of(FIRST, SECOND), 2, 2, Map.of("COMPLETED", 1L, "FAILED", 1L)));

        int exit = runner(search, corpus, false).evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.CORPUS_ERROR);
        assertThat(search.calls).isZero();
    }

    @Test
    void evaluate_ShouldStopBeforeSearch_WhenMeaningDataIsMissingForAPolicyThatNeedsIt() {
        StubEvaluationSearch search = new StubEvaluationSearch(EvaluationRunnerTest::goodAnswer);
        StubCorpusProjection corpus = new StubCorpusProjection(() -> new ProjectionOutcome(
                Set.of(FIRST, SECOND), 2, 0, Map.of("PARTIAL", 2L)));

        int exit = runner(search, corpus, false).evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.CORPUS_ERROR);
        assertThat(search.calls).isZero();
    }

    @Test
    void evaluate_ShouldRun_WhenMeaningDataIsMissingButNoPolicyNeedsIt() {
        StubEvaluationSearch search = new StubEvaluationSearch(EvaluationRunnerTest::goodAnswer);
        StubCorpusProjection corpus = new StubCorpusProjection(() -> new ProjectionOutcome(
                Set.of(FIRST, SECOND), 2, 0, Map.of("PARTIAL", 2L)));

        int exit = runner(search, corpus, false, List.of(SearchPolicy.S0, SearchPolicy.S1)).evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.OK);
        assertThat(search.calls).isEqualTo(4);
    }

    @Test
    void evaluate_ShouldReturnTheCorpusExit_WhenProjectionTimesOut() {
        StubCorpusProjection corpus = new StubCorpusProjection(() -> {
            throw new ProjectionTimeoutException(Map.of("PENDING", 2L));
        });
        StubEvaluationSearch search = new StubEvaluationSearch(EvaluationRunnerTest::goodAnswer);

        int exit = runner(search, corpus, false).evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.CORPUS_ERROR);
        assertThat(search.calls).isZero();
    }

    @Test
    void evaluate_ShouldReturnTheRetrievalExit_WhenSearchIsUnavailable() {
        StubEvaluationSearch search = new StubEvaluationSearch((call, query, policy) -> {
            throw new EvaluationUnavailableException(new IllegalStateException("no database"));
        });

        int exit = runner(search, readyCorpus(), false).evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.RETRIEVAL_ERROR);
    }

    @Test
    void evaluate_ShouldReturnTheRepeatExit_WhenTheSecondRunGivesOtherIds() throws IOException {
        // Each run makes 4 calls. The calls after the fourth return the ids in another order.
        StubEvaluationSearch search = new StubEvaluationSearch((call, query, policy) ->
                call > 4 && query.equals("alpha")
                        ? result(List.of(SECOND, FIRST), policy, false)
                        : goodAnswer(call, query, policy));

        int exit = runner(search, readyCorpus(), true).evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.NOT_REPEATABLE);
        JsonNode report = readReport();
        assertThat(report.get("repeatCheck").asString()).isEqualTo("DIFFERENT");
        assertThat(report.get("warnings").get(0).asString()).contains("a-case with S1");
    }

    @Test
    void evaluate_ShouldReturnZero_WhenTheSecondRunGivesTheSameIds() throws IOException {
        StubEvaluationSearch search = new StubEvaluationSearch(EvaluationRunnerTest::goodAnswer);

        int exit = runner(search, readyCorpus(), true).evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.OK);
        assertThat(search.calls).isEqualTo(8);
        assertThat(readReport().get("repeatCheck").asString()).isEqualTo("SAME");
    }

    @Test
    void evaluate_ShouldReturnTheWriteExit_WhenTheReportDirectoryCannotBeCreated() throws IOException {
        Path blocked = Files.writeString(directory.resolve("blocked"), "x");
        StubEvaluationSearch search = new StubEvaluationSearch(EvaluationRunnerTest::goodAnswer);
        EvaluationRunner runner = runner(search, readyCorpus(), false, POLICIES, blocked);

        int exit = runner.evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.WRITE_ERROR);
    }

    @Test
    void evaluate_ShouldNotCatchTheFailure_WhenTheErrorIsAProgrammingError() {
        StubEvaluationSearch search = new StubEvaluationSearch((call, query, policy) -> {
            throw new IllegalStateException("a bug");
        });
        EvaluationRunner runner = runner(search, readyCorpus(), false);

        assertThatThrownBy(runner::evaluate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void evaluate_ShouldRunOnlyTheCasesOutsideTheHoldout_WhenTheSplitIsTune() throws IOException {
        split = DatasetSplit.TUNE;
        StubEvaluationSearch search = new StubEvaluationSearch(EvaluationRunnerTest::goodAnswer);

        int exit = runner(search, readyCorpus(), false).evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.OK);
        assertThat(search.calls).isEqualTo(2);
        JsonNode input = readReport().get("input");
        assertThat(input.get("split").asString()).isEqualTo("TUNE");
        assertThat(input.get("caseCount").asInt()).isEqualTo(1);
    }

    @Test
    void evaluate_ShouldRunOnlyTheHeldOutCases_WhenTheSplitIsHoldout() throws IOException {
        split = DatasetSplit.HOLDOUT;
        StubEvaluationSearch search = new StubEvaluationSearch(EvaluationRunnerTest::goodAnswer);

        int exit = runner(search, readyCorpus(), false).evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.OK);
        assertThat(search.calls).isEqualTo(2);
        JsonNode input = readReport().get("input");
        assertThat(input.get("split").asString()).isEqualTo("HOLDOUT");
        assertThat(input.get("caseCount").asInt()).isEqualTo(1);
    }

    @Test
    void evaluate_ShouldStopBeforeRetrieval_WhenNoCaseIsInTheSplit() throws IOException {
        split = DatasetSplit.HOLDOUT;
        StubEvaluationSearch search = new StubEvaluationSearch(EvaluationRunnerTest::goodAnswer);
        StubCorpusProjection corpus = readyCorpus();
        EvaluationRunner runner = runner(search, corpus, false);
        Files.writeString(directory.resolve("cases.yaml"),
                DATASET.replace("holdout: true", "holdout: false"));

        int exit = runner.evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.DATASET_ERROR);
        assertThat(corpus.calls).isZero();
        assertThat(search.calls).isZero();
    }

    @Test
    void evaluate_ShouldWriteTheChangedConfigValues_WhenTheConfigDiffers() throws IOException {
        configChanges = List.of(new ConfigChange("ranking.timeWeight", "0.1", "0.2"));
        StubEvaluationSearch search = new StubEvaluationSearch(EvaluationRunnerTest::goodAnswer);

        int exit = runner(search, readyCorpus(), false).evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.OK);
        JsonNode changes = readReport().get("input").get("configChanges");
        assertThat(changes.size()).isEqualTo(1);
        assertThat(changes.get(0).get("field").asString()).isEqualTo("ranking.timeWeight");
        assertThat(changes.get(0).get("from").asString()).isEqualTo("0.1");
        assertThat(changes.get(0).get("to").asString()).isEqualTo("0.2");
    }

    @Test
    void evaluate_ShouldWriteRowsSortedByCaseAndPolicy_WhenThePoliciesAreInAnotherOrder() throws IOException {
        StubEvaluationSearch search = new StubEvaluationSearch(EvaluationRunnerTest::goodAnswer);

        int exit = runner(search, readyCorpus(), false,
                List.of(SearchPolicy.S5, SearchPolicy.S1)).evaluate();

        assertThat(exit).isEqualTo(EvaluationRunner.OK);
        JsonNode cases = readReport().get("cases");
        assertThat(rowKeys(cases)).containsExactly(
                "a-case S1", "a-case S5", "b-case S1", "b-case S5");
        JsonNode found = cases.get(0);
        assertThat(found.get("family").asString()).isEqualTo("EXACT");
        assertThat(found.get("excluded").asBoolean()).isFalse();
        assertThat(found.get("ndcg").asDouble()).isEqualTo(1.0);
        assertThat(found.get("reason").isNull()).isTrue();
        JsonNode noResult = cases.get(2);
        assertThat(noResult.get("ndcg").isNull()).isTrue();
        assertThat(noResult.get("nonEmptyOnNoResult").asBoolean()).isFalse();
    }

    @Test
    void evaluate_ShouldMarkTheRowAsExcludedWithNoNumbers_WhenAPolicyFallsBack() throws IOException {
        StubEvaluationSearch search = new StubEvaluationSearch((call, query, policy) ->
                policy == SearchPolicy.S5
                        ? result(List.of(SECOND), SearchPolicy.S1, true)
                        : goodAnswer(call, query, policy));

        runner(search, readyCorpus(), false).evaluate();

        JsonNode cases = readReport().get("cases");
        assertThat(cases.size()).isEqualTo(4);
        JsonNode scored = cases.get(0);
        assertThat(scored.get("policy").asString()).isEqualTo("S1");
        assertThat(scored.get("excluded").asBoolean()).isFalse();
        JsonNode excluded = cases.get(1);
        assertThat(excluded.get("policy").asString()).isEqualTo("S5");
        assertThat(excluded.get("excluded").asBoolean()).isTrue();
        assertThat(excluded.get("reason").asString()).contains("Requested S5");
        assertThat(excluded.get("ndcg").isNull()).isTrue();
        assertThat(excluded.get("unjudged").isNull()).isTrue();
    }

    @Test
    void evaluate_ShouldGiveTheFamilyScoreAsTheMeanOfItsRows_WhenAFamilyHasTwoCases() throws IOException {
        StubEvaluationSearch search = new StubEvaluationSearch((call, query, policy) ->
                result(query.equals("alpha") ? List.of(FIRST, SECOND) : List.of(SECOND), policy, false));
        EvaluationRunner runner = runner(search, readyCorpus(), false);
        Files.writeString(directory.resolve("cases.yaml"), TWO_EXACT_CASES);

        runner.evaluate();

        JsonNode report = readReport();
        List<Double> rowScores = report.get("cases").values().stream()
                .filter(row -> row.get("policy").asString().equals("S1"))
                .map(row -> row.get("ndcg").asDouble())
                .toList();
        assertThat(rowScores).hasSize(2);
        assertThat(rowScores.get(0)).isEqualTo(1.0);
        assertThat(rowScores.get(1)).isLessThan(1.0);
        JsonNode family = report.get("byFamily").values().stream()
                .filter(item -> item.get("policy").asString().equals("S1"))
                .findFirst()
                .orElseThrow();
        double mean = rowScores.stream().mapToDouble(Double::doubleValue).average().orElseThrow();
        assertThat(family.get("summary").get("ndcg").asDouble()).isCloseTo(mean, within(0.0001));
    }

    private EvaluationRunner runner(EvaluationSearch search, CorpusProjection corpus, boolean repeat) {
        return runner(search, corpus, repeat, POLICIES);
    }

    private EvaluationRunner runner(EvaluationSearch search, CorpusProjection corpus,
                                    boolean repeat, List<SearchPolicy> policies) {
        return runner(search, corpus, repeat, policies, directory.resolve("reports"));
    }

    private EvaluationRunner runner(EvaluationSearch search, CorpusProjection corpus,
                                    boolean repeat, List<SearchPolicy> policies, Path reports) {
        try {
            Files.writeString(directory.resolve("cases.yaml"), DATASET);
            Files.writeString(directory.resolve("corpus.sql.sha256"), CHECKSUM + "  corpus.sql\n");
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        }
        EvaluationProperties properties = new EvaluationProperties(
                directory.resolve("cases.yaml"),
                directory.resolve("corpus.sql.sha256"),
                policies,
                reports,
                Duration.ofSeconds(5),
                repeat,
                "test-commit", split);
        return new EvaluationRunner(properties, new DatasetReader(), corpus, search,
                () -> configChanges, new ReportWriter(),
                Clock.fixed(Instant.parse("2026-12-01T10:00:00Z"), ZoneOffset.UTC));
    }

    private static StubCorpusProjection readyCorpus() {
        return new StubCorpusProjection(
                () -> new ProjectionOutcome(Set.of(FIRST, SECOND), 2, 2, Map.of("COMPLETED", 2L)));
    }

    private static EvaluationResult goodAnswer(int call, String query, SearchPolicy policy) {
        List<UUID> ids = query.equals("alpha") ? List.of(FIRST, SECOND) : List.of();
        return result(ids, policy, false);
    }

    private static EvaluationResult result(List<UUID> ids, SearchPolicy ran, boolean degraded) {
        return new EvaluationResult(ids, ran, degraded, "m1-test", 1L, null);
    }

    private JsonNode readReport() throws IOException {
        try (Stream<Path> files = Files.list(directory.resolve("reports"))) {
            Path json = files.filter(file -> file.toString().endsWith(".json")).findFirst().orElseThrow();
            return JSON.readTree(Files.readString(json));
        }
    }

    private static JsonNode overall(JsonNode report, String policy) {
        return report.get("overall").values().stream()
                .filter(item -> item.get("policy").asString().equals(policy))
                .findFirst()
                .orElseThrow();
    }

    private static List<String> rowKeys(JsonNode cases) {
        return cases.values().stream()
                .map(row -> row.get("caseId").asString() + " " + row.get("policy").asString())
                .toList();
    }

    @FunctionalInterface
    private interface Answer {
        EvaluationResult answer(int call, String query, SearchPolicy policy);
    }

    private static final class StubEvaluationSearch implements EvaluationSearch {

        private final Answer answer;
        private int calls;

        StubEvaluationSearch(Answer answer) {
            this.answer = answer;
        }

        @Override
        public EvaluationResult run(String query, Set<ContentType> types, SearchPolicy policy) {
            calls++;
            return answer.answer(calls, query, policy);
        }
    }

    private static final class StubCorpusProjection implements CorpusProjection {

        private final Supplier<ProjectionOutcome> outcome;
        private int calls;

        StubCorpusProjection(Supplier<ProjectionOutcome> outcome) {
            this.outcome = outcome;
        }

        @Override
        public ProjectionOutcome projectAndAwait(Duration timeout) {
            calls++;
            return outcome.get();
        }
    }
}
