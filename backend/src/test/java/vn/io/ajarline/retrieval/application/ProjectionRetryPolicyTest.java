package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class ProjectionRetryPolicyTest {

    private final ProjectionRetryPolicy policy = new ProjectionRetryPolicy();

    @ParameterizedTest
    @CsvSource({
            "1, PT5S",
            "2, PT30S",
            "3, PT2M"
    })
    void delayAfter_ShouldReturnLongerDelay_WhenAttemptsAreLeft(
            int attemptCount, Duration delay) {
        assertThat(policy.delayAfter(attemptCount)).contains(delay);
    }

    @ParameterizedTest
    @ValueSource(ints = {4, 5})
    void delayAfter_ShouldReturnEmpty_WhenNoAttemptIsLeft(int attemptCount) {
        assertThat(policy.delayAfter(attemptCount)).isEmpty();
    }
}
