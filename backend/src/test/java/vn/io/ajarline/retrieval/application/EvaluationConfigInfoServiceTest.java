package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;
import vn.io.ajarline.retrieval.contract.ConfigChange;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class EvaluationConfigInfoServiceTest {

    @TempDir
    Path directory;

    @Test
    void changes_ShouldBeEmpty_WhenNoFileIsGiven() {
        EvaluationConfigInfoService service = service(null);

        assertThat(service.changes()).isEmpty();
    }

    @Test
    void changes_ShouldListTheChangedValues_WhenAFileIsGiven() throws IOException {
        Path file = Files.writeString(directory.resolve("candidate.yaml"), """
                version: m1-cand-rrf-1
                rrfK: 40
                """);

        EvaluationConfigInfoService service = service(file);

        assertThat(service.changes()).containsExactly(new ConfigChange("rrfK", "60", "40"));
    }

    private static EvaluationConfigInfoService service(Path file) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("evaluation");
        return new EvaluationConfigInfoService(
                new CandidateConfigLoader(new CandidateProperties(file), environment));
    }
}
