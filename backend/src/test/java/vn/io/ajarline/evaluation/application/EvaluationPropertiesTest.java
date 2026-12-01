package vn.io.ajarline.evaluation.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import vn.io.ajarline.evaluation.model.DatasetSplit;
import vn.io.ajarline.retrieval.contract.SearchPolicy;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EvaluationPropertiesTest {

    private static final String PREFIX = "ajarline.evaluation.";
    private static final String[] VALID = {
            PREFIX + "dataset-path=cases.yaml",
            PREFIX + "corpus-checksum-file=corpus.sql.sha256",
            PREFIX + "policies=S0,S1,S5",
            PREFIX + "report-directory=reports",
            PREFIX + "projection-timeout=5m",
            PREFIX + "repeat-check=true",
            PREFIX + "source-commit=abc123",
            PREFIX + "split=TUNE"
    };

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(OnlyProperties.class);

    @Test
    void bind_ShouldReadEveryValue_WhenTheSettingsAreComplete() {
        runner.withPropertyValues(VALID).run(context -> {
            EvaluationProperties properties = context.getBean(EvaluationProperties.class);

            assertThat(properties.datasetPath()).isEqualTo(Path.of("cases.yaml"));
            assertThat(properties.policies())
                    .containsExactly(SearchPolicy.S0, SearchPolicy.S1, SearchPolicy.S5);
            assertThat(properties.projectionTimeout()).isEqualTo(Duration.ofMinutes(5));
            assertThat(properties.repeatCheck()).isTrue();
            assertThat(properties.sourceCommit()).isEqualTo("abc123");
            assertThat(properties.split()).isEqualTo(DatasetSplit.TUNE);
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"dataset-path", "corpus-checksum-file", "policies",
            "report-directory", "projection-timeout", "repeat-check", "source-commit", "split"})
    void start_ShouldFail_WhenASettingIsMissing(String key) {
        runner.withPropertyValues(without(key))
                .run(context -> assertThat(context).getFailure()
                        .hasStackTraceContaining(PREFIX + key));
    }

    @Test
    void start_ShouldFail_WhenAPolicyIsListedTwice() {
        runner.withPropertyValues(VALID)
                .withPropertyValues(PREFIX + "policies=S1,S1")
                .run(context -> assertThat(context).getFailure()
                        .hasStackTraceContaining(PREFIX + "policies"));
    }

    @Test
    void start_ShouldFail_WhenTheTimeoutIsZero() {
        runner.withPropertyValues(VALID)
                .withPropertyValues(PREFIX + "projection-timeout=0s")
                .run(context -> assertThat(context).getFailure()
                        .hasStackTraceContaining(PREFIX + "projection-timeout"));
    }

    @Test
    void start_ShouldFail_WhenTheSplitIsNotKnown() {
        runner.withPropertyValues(VALID)
                .withPropertyValues(PREFIX + "split=SOME")
                .run(context -> assertThat(context).getFailure()
                        .hasStackTraceContaining(PREFIX + "split"));
    }

    @Test
    void usesMeaning_ShouldBeTrue_WhenAPolicyReadsTheMeaning() {
        EvaluationProperties onlyWords = properties(List.of(SearchPolicy.S0, SearchPolicy.S1));
        EvaluationProperties withMeaning = properties(List.of(SearchPolicy.S1, SearchPolicy.S3));

        assertThat(onlyWords.usesMeaning()).isFalse();
        assertThat(withMeaning.usesMeaning()).isTrue();
    }

    private static EvaluationProperties properties(List<SearchPolicy> policies) {
        return new EvaluationProperties(
                Path.of("cases.yaml"), Path.of("corpus.sql.sha256"), policies,
                Path.of("reports"), Duration.ofMinutes(1), false, "abc123", DatasetSplit.ALL);
    }

    private static String[] without(String key) {
        return Arrays.stream(VALID)
                .filter(value -> !value.startsWith(PREFIX + key + "="))
                .toArray(String[]::new);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(EvaluationProperties.class)
    static class OnlyProperties {
    }
}
