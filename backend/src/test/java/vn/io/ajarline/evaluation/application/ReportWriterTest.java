package vn.io.ajarline.evaluation.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;
import vn.io.ajarline.evaluation.model.DatasetSplit;
import vn.io.ajarline.evaluation.model.EvaluationReport;
import vn.io.ajarline.evaluation.model.FamilyScore;
import vn.io.ajarline.evaluation.model.LatencySummary;
import vn.io.ajarline.evaluation.model.OverallScore;
import vn.io.ajarline.evaluation.model.QueryFamily;
import vn.io.ajarline.evaluation.model.ScoreSummary;
import vn.io.ajarline.retrieval.contract.ConfigChange;
import vn.io.ajarline.retrieval.contract.SearchPolicy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReportWriterTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String CHECKSUM = "d".repeat(64);
    private static final UUID FIRST = new UUID(0, 1);
    private static final UUID SECOND = new UUID(0, 2);

    private final ReportWriter writer = new ReportWriter();

    @TempDir
    Path directory;

    @Test
    void write_ShouldWriteBothFiles_WhenTheDirectoryDoesNotExist() {
        Path reports = directory.resolve("reports").resolve("nested");

        ReportWriter.ReportFiles files = writer.write(sampleReport("2026-12-01T10:15:30.123Z"), reports);

        assertThat(files.json().getFileName().toString())
                .isEqualTo("evaluation-20261201T101530123Z-m1-uncalibrated-5.json");
        assertThat(files.markdown().getFileName().toString())
                .isEqualTo("evaluation-20261201T101530123Z-m1-uncalibrated-5.md");
        assertThat(files.json()).exists();
        assertThat(files.markdown()).exists();
    }

    @Test
    void toJson_ShouldHaveEveryInputKey_WhenTheReportIsWritten() {
        JsonNode report = JSON.readTree(writer.toJson(sampleReport("2026-12-01T10:15:30.123Z")));

        assertThat(report.propertyNames()).containsExactly(
                "byFamily", "cases", "degradedCases", "input", "orderingViolations", "overall",
                "repeatCheck", "runInfo", "warnings");
        assertThat(report.get("input").propertyNames()).containsExactly(
                "caseCount", "configChanges", "configVersion", "corpusChecksum",
                "datasetRevision", "entities", "modelRevision", "policies", "publicItems",
                "semanticReady", "sourceCommit", "split", "vocabularyVersion");
        assertThat(report.get("input").get("configVersion").asString()).isEqualTo("m1-uncalibrated-5");
        assertThat(report.get("input").get("modelRevision").isNull()).isTrue();
        assertThat(report.get("input").get("split").asString()).isEqualTo("TUNE");
        JsonNode change = report.get("input").get("configChanges").get(0);
        assertThat(change.get("field").asString()).isEqualTo("ranking.timeWeight");
        assertThat(change.get("from").asString()).isEqualTo("0.1");
        assertThat(change.get("to").asString()).isEqualTo("0.2");
        assertThat(report.get("byFamily").get(0).get("summary").get("ndcg").asDouble()).isEqualTo(0.8333);
        assertThat(report.get("byFamily").get(0).get("summary").get("recall").isNull()).isTrue();
    }

    @Test
    void toJson_ShouldDifferOnlyInRunInfo_WhenOnlyTheTimeAndLatencyChange() {
        JsonNode first = withoutRunInfo(sampleReport("2026-12-01T10:15:30.123Z", 1.5));
        JsonNode second = withoutRunInfo(sampleReport("2026-12-02T08:00:00.000Z", 9.5));

        assertThat(first).isEqualTo(second);
    }

    @Test
    void toJson_ShouldWriteOneRowForEveryCaseAndPolicy_WhenTheReportHasCaseRows() {
        JsonNode cases = JSON.readTree(writer.toJson(sampleReport("2026-12-01T10:15:30.123Z")))
                .get("cases");

        assertThat(cases.size()).isEqualTo(2);
        assertThat(cases.get(0).propertyNames()).containsExactly(
                "caseId", "excluded", "family", "mrr", "ndcg", "nonEmptyOnNoResult",
                "policy", "reason", "recall", "unjudged");
        JsonNode scored = cases.get(0);
        assertThat(scored.get("caseId").asString()).isEqualTo("case-1");
        assertThat(scored.get("family").asString()).isEqualTo("EXACT");
        assertThat(scored.get("excluded").asBoolean()).isFalse();
        assertThat(scored.get("ndcg").asDouble()).isEqualTo(1.0);
        assertThat(scored.get("mrr").asDouble()).isEqualTo(0.5);
        assertThat(scored.get("recall").isNull()).isTrue();
        assertThat(scored.get("reason").isNull()).isTrue();
        JsonNode excluded = cases.get(1);
        assertThat(excluded.get("excluded").asBoolean()).isTrue();
        assertThat(excluded.get("reason").asString()).contains("Requested S5");
        assertThat(excluded.get("ndcg").isNull()).isTrue();
        assertThat(excluded.get("unjudged").isNull()).isTrue();
    }

    @Test
    void toMarkdown_ShouldShowScoresAndTheUncalibratedNote_WhenTheConfigIsUncalibrated() {
        String markdown = writer.toMarkdown(sampleReport("2026-12-01T10:15:30.123Z"));

        assertThat(markdown).contains("# Evaluation report m1-uncalibrated-5");
        assertThat(markdown).contains("The config is uncalibrated.");
        assertThat(markdown).contains("| exact | S1 | 2 | 0 | 0.8333 | n/a | 1.0000 | 1 | 0 | n/a |");
        assertThat(markdown).contains("| case-2 | S1 | " + FIRST + " | " + SECOND + " |");
        assertThat(markdown).contains("| Split | TUNE |");
        assertThat(markdown).contains("| ranking.timeWeight | 0.1 | 0.2 |");
    }

    @Test
    void write_ShouldLeaveNoFile_WhenTheSecondFileCannotBeWritten() throws IOException {
        EvaluationReport report = sampleReport("2026-12-01T10:15:30.123Z");
        Path reports = Files.createDirectories(directory.resolve("reports"));
        String blocked = ReportWriter.baseName(report) + ".md";
        // A folder that is not empty cannot be replaced by a file.
        Path folder = Files.createDirectories(reports.resolve(blocked));
        Files.writeString(folder.resolve("keep.txt"), "x");

        assertThatThrownBy(() -> writer.write(report, reports))
                .isInstanceOf(UncheckedIOException.class);

        try (Stream<Path> remaining = Files.list(reports)) {
            assertThat(remaining.map(path -> path.getFileName().toString()))
                    .containsExactly(blocked);
        }
    }

    @Test
    void input_ShouldRejectMissingFields_WhenARequiredFieldIsNull() {
        List<SearchPolicy> policies = List.of(SearchPolicy.S1);
        List<ConfigChange> none = List.of();

        assertThatThrownBy(() -> new EvaluationReport.Input(
                1, null, 1, 1, 1, 1, null, "abc", "m1", null, policies, DatasetSplit.ALL, none))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EvaluationReport.Input(
                1, CHECKSUM, 1, 1, 1, 1, null, null, "m1", null, policies, DatasetSplit.ALL, none))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EvaluationReport.Input(
                1, CHECKSUM, 1, 1, 1, 1, null, "abc", null, null, policies, DatasetSplit.ALL, none))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EvaluationReport.Input(
                1, CHECKSUM, 1, 1, 1, 1, null, "abc", "m1", null, null, DatasetSplit.ALL, none))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EvaluationReport.Input(
                1, CHECKSUM, 1, 1, 1, 1, null, "abc", "m1", null, policies, null, none))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EvaluationReport.Input(
                1, CHECKSUM, 1, 1, 1, 1, null, "abc", "m1", null, policies, DatasetSplit.ALL, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private JsonNode withoutRunInfo(EvaluationReport report) {
        ObjectNode tree = (ObjectNode) JSON.readTree(writer.toJson(report));
        tree.remove("runInfo");
        return tree;
    }

    private static EvaluationReport sampleReport(String runAt) {
        return sampleReport(runAt, 1.5);
    }

    private static EvaluationReport sampleReport(String runAt, double p50Millis) {
        EvaluationReport.Input input = new EvaluationReport.Input(
                3, CHECKSUM, 2, 72, 72, 72, null, "0123abc", "m1-uncalibrated-5", null,
                List.of(SearchPolicy.S1), DatasetSplit.TUNE,
                List.of(new ConfigChange("ranking.timeWeight", "0.1", "0.2")));
        ScoreSummary summary = new ScoreSummary(2, 0, 0.8333, null, 1.0, 1, 0, null);
        return new EvaluationReport(
                input,
                List.of(),
                EvaluationReport.RepeatCheck.NOT_RUN,
                List.of(new FamilyScore(QueryFamily.EXACT, SearchPolicy.S1, summary)),
                List.of(new OverallScore(SearchPolicy.S1, summary)),
                List.of(
                        new EvaluationReport.CaseResult(
                                "case-1", QueryFamily.EXACT, SearchPolicy.S1,
                                false, null, 1.0, null, 0.5, 1, null),
                        new EvaluationReport.CaseResult(
                                "case-2", QueryFamily.EXACT, SearchPolicy.S5,
                                true, "Degraded search. Requested S5, ran S1.",
                                null, null, null, null, null)),
                List.of(new EvaluationReport.OrderingViolation(
                        "case-2", SearchPolicy.S1, FIRST, SECOND)),
                List.of(),
                new EvaluationReport.RunInfo(
                        Instant.parse(runAt),
                        new EvaluationReport.Machine("Test OS", "test-arch", 8, "25"),
                        List.of(new LatencySummary(SearchPolicy.S1, 2, p50Millis, 2.0))));
    }
}
