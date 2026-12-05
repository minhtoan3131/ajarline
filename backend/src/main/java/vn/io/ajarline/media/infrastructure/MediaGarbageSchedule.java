package vn.io.ajarline.media.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import vn.io.ajarline.media.application.MediaGarbageCollector;

/**
 * Runs the media cleanup on a schedule when it is enabled.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnBooleanProperty("ajarline.media.gc.enabled")
public class MediaGarbageSchedule {
    private static final Logger LOG = LoggerFactory.getLogger(MediaGarbageSchedule.class);

    private final MediaGarbageCollector collector;

    public MediaGarbageSchedule(MediaGarbageCollector collector) {
        this.collector = collector;
    }

    @Scheduled(cron = "${ajarline.media.gc.cron}")
    void clean() {
        try {
            collector.run();
        } catch (RuntimeException exception) {
            LOG.error("The media cleanup failed.", exception);
        }
    }

    // Without this class, Spring ignores every @Scheduled method.
    @Configuration(proxyBeanMethods = false)
    @EnableScheduling
    static class Scheduling {
    }
}
