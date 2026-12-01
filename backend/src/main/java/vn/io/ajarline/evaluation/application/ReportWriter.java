package vn.io.ajarline.evaluation.application;

import org.springframework.stereotype.Component;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;
import vn.io.ajarline.evaluation.model.EvaluationReport;
import vn.io.ajarline.evaluation.model.FamilyScore;
import vn.io.ajarline.evaluation.model.LatencySummary;
import vn.io.ajarline.evaluation.model.OverallScore;
import vn.io.ajarline.evaluation.model.QueryFamily;
import vn.io.ajarline.evaluation.model.ScoreSummary;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Writes a report as JSON and as Markdown. Each file is written to a temporary file first,
 * so a failed run leaves no half report.
 */
@Component
public class ReportWriter {

    private static final DateTimeFormatter STAMP =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmssSSS'Z'").withZone(ZoneOffset.UTC);

    // The names are fixed here, so the key order does not depend on a library default.
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(SerializationFeature.INDENT_OUTPUT)
            .enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
            // Records use their constructor as a creator. Without this, the constructor order wins.
            .disable(MapperFeature.SORT_CREATOR_PROPERTIES_FIRST)
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .build();

    public record ReportFiles(Path json, Path markdown) {
    }

    /**
     * @throws java.io.UncheckedIOException when a file cannot be written
     */
    public ReportFiles write(EvaluationReport report, Path directory) {
        String name = baseName(report);
        Path json = directory.resolve(name + ".json");
        Path markdown = directory.resolve(name + ".md");
        Path jsonTemporary = directory.resolve(name + ".json.tmp");
        Path markdownTemporary = directory.resolve(name + ".md.tmp");
        List<Path> created = new ArrayList<>();
        boolean done = false;
        try {
            Files.createDirectories(directory);
            Files.writeString(jsonTemporary, toJson(report));
            Files.writeString(markdownTemporary, toMarkdown(report));
            Files.move(jsonTemporary, json, StandardCopyOption.ATOMIC_MOVE);
            created.add(json);
            Files.move(markdownTemporary, markdown, StandardCopyOption.ATOMIC_MOVE);
            done = true;
            return new ReportFiles(json, markdown);
        } catch (IOException failure) {
            throw new UncheckedIOException("The report cannot be written.", failure);
        } finally {
            if (!done) {
                deleteQuietly(jsonTemporary);
                deleteQuietly(markdownTemporary);
                created.forEach(ReportWriter::deleteQuietly);
            }
        }
    }

    static String baseName(EvaluationReport report) {
        String version = report.input().configVersion().replaceAll("[^A-Za-z0-9._-]", "_");
        return "evaluation-" + STAMP.format(report.runInfo().runAt()) + "-" + version;
    }

    String toJson(EvaluationReport report) {
        return JSON.writeValueAsString(report) + "\n";
    }

    String toMarkdown(EvaluationReport report) {
        StringBuilder text = new StringBuilder();
        EvaluationReport.Input input = report.input();

        text.append("# Evaluation report ").append(input.configVersion()).append("\n\n");
        if (input.configVersion().contains("uncalibrated")) {
            text.append("The config is uncalibrated. This report is the starting point.\n\n");
        }

        text.append("## Warnings\n\n");
        if (report.warnings().isEmpty()) {
            text.append("None.\n");
        }
        report.warnings().forEach(warning -> text.append("- ").append(warning).append('\n'));
        text.append("\nRepeat check: ").append(report.repeatCheck()).append("\n\n");

        text.append("## Input\n\n");
        header(text, "Item", "Value");
        row(text, "Dataset revision", input.datasetRevision());
        row(text, "Corpus checksum", input.corpusChecksum());
        row(text, "Cases", input.caseCount());
        row(text, "Public items", input.publicItems());
        row(text, "Search entities", input.entities());
        row(text, "Entities ready for meaning search", input.semanticReady());
        row(text, "Model revision", orNone(input.modelRevision()));
        row(text, "Source commit", input.sourceCommit());
        row(text, "Config version", input.configVersion());
        row(text, "Vocabulary version", orNone(input.vocabularyVersion()));
        row(text, "Policies", input.policies());
        row(text, "Split", input.split());

        text.append("\n## Config changes\n\n");
        header(text, "Value", "Built-in set", "This run");
        input.configChanges().forEach(change ->
                row(text, change.field(), change.from(), change.to()));

        text.append("\n## Scores by family\n\n");
        scoreHeader(text, "Family");
        for (FamilyScore score : report.byFamily()) {
            scoreRow(text, familyId(score.family()), score.policy(), score.summary());
        }

        text.append("\n## Scores over all cases\n\n");
        text.append("Do not decide from this table alone. Read the families first.\n\n");
        scoreHeader(text, "Scope");
        for (OverallScore score : report.overall()) {
            scoreRow(text, "all", score.policy(), score.summary());
        }

        text.append("\n## Ordering violations\n\n");
        header(text, "Case", "Policy", "Before", "After");
        report.orderingViolations().forEach(violation -> row(text,
                violation.caseId(), violation.policy(), violation.before(), violation.after()));

        text.append("\n## Degraded cases\n\n");
        header(text, "Case", "Policy", "Reason");
        report.degradedCases().forEach(degraded ->
                row(text, degraded.caseId(), degraded.policy(), degraded.reason()));

        text.append("\n## Latency\n\n");
        header(text, "Policy", "Runs", "p50 ms", "p95 ms");
        for (LatencySummary latency : report.runInfo().latency()) {
            row(text, latency.policy(), latency.runs(),
                    number(latency.p50Millis()), number(latency.p95Millis()));
        }

        EvaluationReport.RunInfo info = report.runInfo();
        text.append("\nRun at ").append(info.runAt())
                .append(" on ").append(info.machine().os())
                .append(' ').append(info.machine().architecture())
                .append(", ").append(info.machine().processors()).append(" processors, Java ")
                .append(info.machine().javaVersion()).append(".\n");
        return text.toString();
    }

    private static void scoreHeader(StringBuilder text, String firstColumn) {
        header(text, firstColumn, "Policy", "Cases", "Excluded", "nDCG@10", "Recall@10", "MRR",
                "Unjudged@10", "Order violations", "Non-empty on no-result");
    }

    private static void scoreRow(StringBuilder text, String scope, Object policy,
                                 ScoreSummary summary) {
        row(text, scope, policy, summary.cases(), summary.excluded(), number(summary.ndcg()),
                number(summary.recall()), number(summary.mrr()), summary.unjudged(),
                summary.orderingViolations(), number(summary.nonEmptyRate()));
    }

    private static String familyId(QueryFamily family) {
        return family.id();
    }

    private static void header(StringBuilder text, String... names) {
        row(text, (Object[]) names);
        text.append('|');
        for (int index = 0; index < names.length; index++) {
            text.append(" --- |");
        }
        text.append('\n');
    }

    private static void row(StringBuilder text, Object... cells) {
        text.append('|');
        for (Object cell : cells) {
            text.append(' ').append(cell).append(" |");
        }
        text.append('\n');
    }

    private static String number(Double value) {
        return value == null ? "n/a" : String.format(Locale.ROOT, "%.4f", value);
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.4f", value);
    }

    private static Object orNone(Object value) {
        return value == null ? "none" : value;
    }

    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // The original failure is the one to report.
        }
    }
}
