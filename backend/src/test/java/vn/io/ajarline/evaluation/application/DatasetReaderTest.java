package vn.io.ajarline.evaluation.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.evaluation.model.DatasetException;
import vn.io.ajarline.evaluation.model.EvaluationCase;
import vn.io.ajarline.evaluation.model.EvaluationDataset;
import vn.io.ajarline.evaluation.model.Judgment;
import vn.io.ajarline.evaluation.model.OrderingConstraint;
import vn.io.ajarline.evaluation.model.QueryFamily;
import vn.io.ajarline.evaluation.model.Relevance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class DatasetReaderTest {

    private static final String CHECKSUM = "c".repeat(64);
    private static final UUID FIRST = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SECOND = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID THIRD = UUID.fromString("00000000-0000-0000-0000-000000000003");

    private static final String HEADER = """
            datasetRevision: 2
            corpusChecksum: "%s"
            cases:
            """.formatted(CHECKSUM);

    private static final String VALID_CASE = """
            - id: exact-1
              query: kafka retention
              allowedResultTypes: [ARTICLE, MODULE]
              category: exact
              judgments:
                - contentId: "%s"
                  relevance: HIGHLY_RELEVANT
                - contentId: "%s"
                  relevance: ACCEPTABLE
              orderingConstraints:
                - before: "%s"
                  after: "%s"
            """.formatted(FIRST, SECOND, FIRST, SECOND);

    private static final String NO_RESULT_CASE = """
            - id: none-1
              query: cooking noodles
              allowedResultTypes: [ARTICLE]
              category: no-result
              expectNoResult: true
            """;

    private final DatasetReader reader = new DatasetReader();

    @TempDir
    Path directory;

    @Test
    void parse_ShouldReadEveryField_WhenTheDatasetIsValid() {
        EvaluationDataset dataset = reader.parse(withCases(VALID_CASE));

        assertThat(dataset.revision()).isEqualTo(2);
        assertThat(dataset.corpusChecksum()).isEqualTo(CHECKSUM);
        EvaluationCase only = dataset.cases().getFirst();
        assertThat(only.id()).isEqualTo("exact-1");
        assertThat(only.query()).isEqualTo("kafka retention");
        assertThat(only.types()).containsExactlyInAnyOrder(ContentType.ARTICLE, ContentType.MODULE);
        assertThat(only.family()).isEqualTo(QueryFamily.EXACT);
        assertThat(only.judgments()).containsExactly(
                new Judgment(FIRST, Relevance.HIGHLY_RELEVANT),
                new Judgment(SECOND, Relevance.ACCEPTABLE));
        assertThat(only.ordering()).containsExactly(new OrderingConstraint(FIRST, SECOND));
        assertThat(only.expectNoResult()).isFalse();
    }

    @Test
    void parse_ShouldAcceptANoResultCase_WhenJudgmentsAreOmitted() {
        EvaluationDataset dataset = reader.parse(withCases(NO_RESULT_CASE));

        EvaluationCase only = dataset.cases().getFirst();
        assertThat(only.expectNoResult()).isTrue();
        assertThat(only.judgments()).isEmpty();
    }

    @Test
    void parse_ShouldReadTheHoldoutFlag_WhenItIsSet() {
        String held = VALID_CASE.replace("  category: exact\n", "  category: exact\n  holdout: true\n");

        EvaluationDataset dataset = reader.parse(withCases(held));

        assertThat(dataset.cases().getFirst().holdout()).isTrue();
    }

    @Test
    void parse_ShouldNotHoldOutTheCase_WhenTheFlagIsOmitted() {
        EvaluationDataset dataset = reader.parse(withCases(VALID_CASE));

        assertThat(dataset.cases().getFirst().holdout()).isFalse();
    }

    @Test
    void parse_ShouldSortCasesById_WhenTheyAreInAnotherOrder() {
        String later = VALID_CASE.replace("exact-1", "b-case");
        String earlier = VALID_CASE.replace("exact-1", "a-case");

        EvaluationDataset dataset = reader.parse(withCases(later, earlier));

        assertThat(dataset.cases()).extracting(EvaluationCase::id).containsExactly("a-case", "b-case");
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @MethodSource("invalidDatasets")
    void parse_ShouldRejectTheDataset_WhenARuleIsBroken(String name, String yaml, String field) {
        assertThatThrownBy(() -> reader.parse(yaml))
                .isInstanceOfSatisfying(DatasetException.class,
                        failure -> assertThat(failure.field()).isEqualTo(field));
    }

    static Stream<Arguments> invalidDatasets() {
        String valid = withCases(VALID_CASE);
        return Stream.of(
                arguments("unknown category",
                        withCases(VALID_CASE.replace("category: exact", "category: nope")),
                        "category"),
                arguments("missing query",
                        withCases(VALID_CASE.replace("  query: kafka retention\n", "")),
                        "query"),
                arguments("unknown relevance",
                        withCases(VALID_CASE.replace("relevance: ACCEPTABLE", "relevance: MAYBE")),
                        "relevance"),
                arguments("unknown type",
                        withCases(VALID_CASE.replace("[ARTICLE, MODULE]", "[ARTICLE, BLOG]")),
                        "allowedResultTypes"),
                arguments("no type",
                        withCases(VALID_CASE.replace("[ARTICLE, MODULE]", "[]")),
                        "allowedResultTypes"),
                arguments("contentId is not a UUID",
                        withCases(VALID_CASE.replace(FIRST.toString(), "not-a-uuid")),
                        "contentId"),
                arguments("contentId is listed twice",
                        withCases(VALID_CASE.replace(SECOND.toString(), FIRST.toString())),
                        "judgments"),
                arguments("ordering uses an unjudged content",
                        withCases(VALID_CASE.replace("after: \"" + SECOND + "\"",
                                "after: \"" + THIRD + "\"")),
                        "orderingConstraints"),
                arguments("no-result case has judgments",
                        withCases(VALID_CASE.replace("category: exact",
                                "category: no-result\n  expectNoResult: true")),
                        "judgments"),
                arguments("case without judgments",
                        withCases(NO_RESULT_CASE.replace("  expectNoResult: true\n", "")),
                        "judgments"),
                arguments("misspelled field",
                        withCases(VALID_CASE.replace("judgments:", "judgements:")),
                        "judgements"),
                arguments("holdout is text",
                        withCases(VALID_CASE.replace("  category: exact\n",
                                "  category: exact\n  holdout: \"true\"\n")),
                        "holdout"),
                arguments("duplicate key",
                        withCases(VALID_CASE.replace("  query: kafka retention\n",
                                "  query: a\n  query: b\n")),
                        "yaml"),
                arguments("duplicate case id", withCases(VALID_CASE, VALID_CASE), "id"),
                arguments("no case", valid.replace("cases:\n", "cases: []\n").lines()
                        .filter(line -> !line.startsWith("  ")).collect(Collectors.joining("\n")),
                        "cases"),
                arguments("revision is zero",
                        valid.replace("datasetRevision: 2", "datasetRevision: 0"),
                        "datasetRevision"),
                arguments("checksum is a number",
                        valid.replace("\"" + CHECKSUM + "\"", "123"),
                        "corpusChecksum"),
                arguments("checksum is too short",
                        valid.replace(CHECKSUM, "abc"),
                        "corpusChecksum"),
                arguments("not YAML", "cases: [unclosed", "yaml"),
                arguments("not a mapping", "- just\n- a list\n", "dataset"));
    }

    @Test
    void parse_ShouldNotShowTheQuery_WhenACaseIsInvalid() {
        String yaml = withCases(VALID_CASE.replace("category: exact", "category: nope"));

        assertThatThrownBy(() -> reader.parse(yaml))
                .isInstanceOf(DatasetException.class)
                .hasMessageContaining("exact-1")
                .hasMessageNotContaining("kafka");
    }

    @Test
    void read_ShouldReadTheFile_WhenItExists() throws IOException {
        Path file = Files.writeString(directory.resolve("cases.yaml"), withCases(VALID_CASE));

        EvaluationDataset dataset = reader.read(file);

        assertThat(dataset.cases()).hasSize(1);
    }

    @Test
    void read_ShouldThrowDatasetException_WhenTheFileDoesNotExist() {
        Path missing = directory.resolve("missing.yaml");

        assertThatThrownBy(() -> reader.read(missing))
                .isInstanceOfSatisfying(DatasetException.class,
                        failure -> assertThat(failure.field()).isEqualTo("file"));
    }

    private static String withCases(String... cases) {
        return HEADER + Arrays.stream(cases)
                .map(item -> item.indent(2))
                .collect(Collectors.joining());
    }
}
