package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.env.MockEnvironment;
import vn.io.ajarline.retrieval.contract.ConfigChange;
import vn.io.ajarline.retrieval.model.RetrievalConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CandidateConfigLoaderTest {

    @TempDir
    Path directory;

    @Test
    void load_ShouldReturnTheBuiltInSet_WhenNoFileIsGiven() {
        CandidateOverride override = load(null, true);

        assertThat(override.config()).isEqualTo(RetrievalConfig.current());
        assertThat(override.changes()).isEmpty();
    }

    @Test
    void load_ShouldReturnTheBuiltInSet_WhenNoFileIsGivenOutsideEvaluation() {
        CandidateOverride override = load(null, false);

        assertThat(override.config()).isEqualTo(RetrievalConfig.current());
    }

    @Test
    void load_ShouldFail_WhenAFileIsGivenOutsideEvaluation() throws IOException {
        Path file = write("version: m1-cand-a-1\n");

        assertThatThrownBy(() -> load(file, false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(CandidateConfigLoader.KEY)
                .hasMessageContaining("evaluation");
    }

    @Test
    void load_ShouldFail_WhenTheFileIsMissing() {
        Path file = directory.resolve("missing.yaml");

        assertThatThrownBy(() -> load(file, true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("missing.yaml")
                .hasMessageContaining("cannot be read");
    }

    @Test
    void load_ShouldKeepTheBuiltInValues_WhenOnlyTheVersionIsGiven() throws IOException {
        CandidateOverride override = load(write("version: m1-cand-same-1\n"), true);

        assertThat(override.config().version()).isEqualTo("m1-cand-same-1");
        assertThat(override.config())
                .usingRecursiveComparison().ignoringFields("version")
                .isEqualTo(RetrievalConfig.current());
        assertThat(override.changes()).isEmpty();
    }

    @Test
    void load_ShouldChangeOnlyTheGivenValues_WhenValuesAreGiven() throws IOException {
        Path file = write("""
                version: m1-cand-semantic-1
                semanticSimilarityThreshold: 0.84
                combinedSemanticFloor: 0.82
                """);

        CandidateOverride override = load(file, true);

        RetrievalConfig builtIn = RetrievalConfig.current();
        assertThat(override.config().semanticSimilarityThreshold()).isEqualTo(0.84);
        assertThat(override.config().combinedSemanticFloor()).isEqualTo(0.82);
        assertThat(override.config().rrfK()).isEqualTo(builtIn.rrfK());
        assertThat(override.config().ranking()).isEqualTo(builtIn.ranking());
        assertThat(override.changes()).containsExactly(
                new ConfigChange("combinedSemanticFloor", "0.8", "0.82"),
                new ConfigChange("semanticSimilarityThreshold", "0.82", "0.84"));
    }

    @Test
    void load_ShouldChangeOnlyTheGivenRankingValues_WhenTheRankingGroupIsGiven()
            throws IOException {
        Path file = write("""
                version: m1-cand-time-1
                ranking:
                  timeWeight: 0.2
                  timeHalfLife: P60D
                """);

        CandidateOverride override = load(file, true);

        assertThat(override.config().ranking().timeWeight()).isEqualTo(0.2);
        assertThat(override.config().ranking().timeHalfLife().toDays()).isEqualTo(60);
        assertThat(override.config().ranking().minFactor())
                .isEqualTo(RetrievalConfig.current().ranking().minFactor());
        assertThat(override.changes()).containsExactly(
                new ConfigChange("ranking.timeHalfLife", "PT720H", "PT1440H"),
                new ConfigChange("ranking.timeWeight", "0.02", "0.2"));
    }

    @Test
    void load_ShouldReplaceTheWholeSet_WhenAWordListIsGiven() throws IOException {
        Path file = write("""
                version: m1-cand-words-1
                lowInformationWords: [là, gì]
                """);

        CandidateOverride override = load(file, true);

        assertThat(override.config().lowInformationWords()).isEqualTo(Set.of("là", "gì"));
        assertThat(override.changes()).hasSize(1);
        assertThat(override.changes().getFirst().field()).isEqualTo("lowInformationWords");
        assertThat(override.changes().getFirst().to()).isEqualTo("[gì, là]");
    }

    @Test
    void load_ShouldNotReportAChange_WhenAValueEqualsTheBuiltInValue() throws IOException {
        Path file = write("""
                version: m1-cand-same-2
                rrfK: 60
                lexicalRrfWeight: 1
                ranking:
                  timeHalfLife: P30D
                """);

        assertThat(load(file, true).changes()).isEmpty();
    }

    @Test
    void load_ShouldReturnTheChangesSortedByField_WhenManyValuesChange() throws IOException {
        Path file = write("""
                version: m1-cand-many-1
                rrfK: 50
                ranking:
                  timeWeight: 0.2
                combinedThreshold: 0.55
                """);

        List<String> fields = load(file, true).changes().stream()
                .map(ConfigChange::field).toList();

        assertThat(fields).containsExactly("combinedThreshold", "ranking.timeWeight", "rrfK");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "'version: m1-cand-x-1\nunknownValue: 1\n'|unknownValue is not a known value",
            "'version: m1-cand-x-1\nranking:\n  nope: 1\n'|ranking.nope is not a known value",
            "'version: m1-cand-x-1\nrrfK: 60.5\n'|rrfK has a value of the wrong kind",
            "'version: m1-cand-x-1\nrrfK: \"60\"\n'|rrfK has a value of the wrong kind",
            "'version: m1-cand-x-1\nsemanticSimilarityThreshold: \"0.8\"\n'"
                    + "|semanticSimilarityThreshold has a value of the wrong kind",
            "'version: m1-cand-x-1\nsemanticSimilarityThreshold:\n'"
                    + "|semanticSimilarityThreshold has a value of the wrong kind",
            "'version: m1-cand-x-1\nlowInformationWords: là\n'"
                    + "|lowInformationWords has a value of the wrong kind",
            "'version: m1-cand-x-1\nranking: 3\n'|ranking must be a group of values",
            "'version: m1-cand-x-1\nranking:\n  timeHalfLife: 30\n'"
                    + "|ranking.timeHalfLife has a value of the wrong kind"})
    void load_ShouldFailAndNameTheValue_WhenAValueIsNotAllowed(String yaml, String message)
            throws IOException {
        Path file = write(yaml);

        assertThatThrownBy(() -> load(file, true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(message);
    }

    @Test
    void load_ShouldFailWithTheRule_WhenTheConfigBreaksARule() throws IOException {
        Path file = write("""
                version: m1-cand-rule-1
                combinedSemanticFloor: 0.9
                """);

        assertThatThrownBy(() -> load(file, true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(
                        "combinedSemanticFloor must be between 0 and semanticSimilarityThreshold");
    }

    @Test
    void load_ShouldFail_WhenTheTimeHalfLifeIsNotADuration() throws IOException {
        Path file = write("""
                version: m1-cand-rule-2
                ranking:
                  timeHalfLife: soon
                """);

        assertThatThrownBy(() -> load(file, true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("timeHalfLife");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "'rrfK: 60\n'",
            "'version: m1-1\n'",
            "'version: m1-uncalibrated-5\n'",
            "'version: 7\n'"})
    void load_ShouldFail_WhenTheVersionIsMissingOrNotACandidate(String yaml) throws IOException {
        Path file = write(yaml);

        assertThatThrownBy(() -> load(file, true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("version is required and must start with m1-cand-");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "'version: [unclosed\n'|is not valid YAML",
            "'version: m1-cand-x-1\nrrfK: 60\nrrfK: 61\n'|is not valid YAML",
            "'- a\n- b\n'|must be a mapping",
            "''|must be a mapping"})
    void load_ShouldFail_WhenTheFileIsNotAMappingOfValues(String yaml, String message)
            throws IOException {
        Path file = write(yaml);

        assertThatThrownBy(() -> load(file, true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(message);
    }

    private CandidateOverride load(Path file, boolean evaluation) {
        MockEnvironment environment = new MockEnvironment();
        if (evaluation) {
            environment.setActiveProfiles("evaluation");
        }
        return new CandidateConfigLoader(new CandidateProperties(file), environment).override();
    }

    private Path write(String yaml) throws IOException {
        return Files.writeString(directory.resolve("candidate.yaml"), yaml);
    }
}
