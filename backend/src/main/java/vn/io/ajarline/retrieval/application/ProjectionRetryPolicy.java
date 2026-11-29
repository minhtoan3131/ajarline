package vn.io.ajarline.retrieval.application;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Decides how long a failed projection job waits before the next attempt.
 */
@Component
public class ProjectionRetryPolicy {

    public static final int MAX_ATTEMPTS = 4;

    // The delay after attempt 1, 2 and 3.
    private static final List<Duration> DELAYS = List.of(
            Duration.ofSeconds(5), Duration.ofSeconds(30), Duration.ofMinutes(2));

    /**
     * @param attemptCount how many times the job was tried, at least 1
     * @return empty when no attempt is left
     */
    public Optional<Duration> delayAfter(int attemptCount) {
        if (attemptCount >= MAX_ATTEMPTS) {
            return Optional.empty();
        }
        return Optional.of(DELAYS.get(attemptCount - 1));
    }
}
