package vn.io.ajarline.retrieval.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Settings of the projection worker. They may differ between environments.
 *
 * @param enabled whether the worker runs on its schedule
 * @param delay the wait between the end of one run and the start of the next
 * @param runningTimeout how long a job may run before it counts as stopped
 */
@ConfigurationProperties("ajarline.projection.worker")
public record ProjectionWorkerProperties(
        boolean enabled,
        Duration delay,
        Duration runningTimeout
) {

    public ProjectionWorkerProperties {
        requirePositive(delay, "delay");
        requirePositive(runningTimeout, "running-timeout");
    }

    private static void requirePositive(Duration value, String key) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(
                    "ajarline.projection.worker." + key + " must be more than zero");
        }
    }
}
