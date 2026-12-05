package vn.io.ajarline.media.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the job that deletes unused media files.
 *
 * @param enabled whether the job runs by itself
 * @param cron when the job runs, as a Spring cron expression
 * @param orphanAge how old a file without an image must be before it is deleted
 * @param deletedAge how long the files of a deleted image stay, counted from the deletion
 */
@ConfigurationProperties("ajarline.media.gc")
public record MediaGcProperties(boolean enabled, String cron, Duration orphanAge, Duration deletedAge) {

    public MediaGcProperties {
        if (cron == null || cron.isBlank()) {
            throw new IllegalArgumentException("ajarline.media.gc.cron is required");
        }
        requirePositive(orphanAge, "orphan-age");
        requirePositive(deletedAge, "deleted-age");
    }

    private static void requirePositive(Duration value, String key) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException("ajarline.media.gc." + key + " must be more than zero");
        }
    }
}
