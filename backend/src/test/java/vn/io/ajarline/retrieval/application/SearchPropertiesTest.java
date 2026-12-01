package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import vn.io.ajarline.retrieval.contract.SearchPolicy;

import static org.assertj.core.api.Assertions.assertThat;

class SearchPropertiesTest {

    private static final String KEY = "ajarline.search.default-policy";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(OnlyProperties.class);

    @ParameterizedTest
    @EnumSource(value = SearchPolicy.class, names = "S0", mode = EnumSource.Mode.EXCLUDE)
    void bind_ShouldSetThePolicy_WhenTheNameIsKnown(SearchPolicy policy) {
        runner.withPropertyValues(KEY + "=" + policy.name())
                .run(context -> assertThat(
                        context.getBean(SearchProperties.class).defaultPolicy())
                        .isEqualTo(policy));
    }

    @Test
    void start_ShouldFail_WhenThePolicyIsMissing() {
        runner.run(context -> assertThat(context).getFailure()
                .hasStackTraceContaining(KEY + " must be S1, S2, S3, S4 or S5"));
    }

    @Test
    void start_ShouldFail_WhenThePolicyIsTheComparisonPolicy() {
        runner.withPropertyValues(KEY + "=S0")
                .run(context -> assertThat(context).getFailure()
                        .hasStackTraceContaining(KEY + " must be S1, S2, S3, S4 or S5"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "S9", "semantic"})
    void start_ShouldFail_WhenThePolicyIsUnknown(String value) {
        runner.withPropertyValues(KEY + "=" + value)
                .run(context -> assertThat(context).getFailure()
                        .hasStackTraceContaining(KEY));
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(SearchProperties.class)
    static class OnlyProperties {
    }
}
