package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class CandidatePropertiesTest {

    private static final String KEY = "ajarline.retrieval.candidate-file";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(OnlyProperties.class);

    @Test
    void bind_ShouldLeaveTheFileEmpty_WhenNoFileIsGiven() {
        runner.run(context -> assertThat(
                context.getBean(CandidateProperties.class).candidateFile()).isNull());
    }

    @Test
    void bind_ShouldLeaveTheFileEmpty_WhenTheValueIsEmpty() {
        runner.withPropertyValues(KEY + "=")
                .run(context -> assertThat(
                        context.getBean(CandidateProperties.class).candidateFile()).isNull());
    }

    @Test
    void bind_ShouldSetTheFile_WhenAPathIsGiven() {
        runner.withPropertyValues(KEY + "=../evaluation/candidates/a.yaml")
                .run(context -> assertThat(
                        context.getBean(CandidateProperties.class).candidateFile())
                        .isEqualTo(Path.of("../evaluation/candidates/a.yaml")));
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(CandidateProperties.class)
    static class OnlyProperties {
    }
}
