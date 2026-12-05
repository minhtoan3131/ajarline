package vn.io.ajarline.media.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.io.ajarline.media.application.MediaGarbageCollector;

class MediaGarbageScheduleTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(MediaGarbageSchedule.class, CollectorConfiguration.class)
            .withPropertyValues("ajarline.media.gc.cron=0 30 3 * * *");

    @Test
    void schedule_ShouldBeCreated_WhenEnabledIsTrue() {
        runner.withPropertyValues("ajarline.media.gc.enabled=true")
                .run(context -> assertThat(context).hasSingleBean(MediaGarbageSchedule.class));
    }

    @Test
    void schedule_ShouldNotBeCreated_WhenEnabledIsFalse() {
        runner.withPropertyValues("ajarline.media.gc.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(MediaGarbageSchedule.class));
    }

    @Test
    void schedule_ShouldNotBeCreated_WhenEnabledIsMissing() {
        runner.run(context -> assertThat(context).doesNotHaveBean(MediaGarbageSchedule.class));
    }

    @Configuration(proxyBeanMethods = false)
    static class CollectorConfiguration {

        @Bean
        MediaGarbageCollector collector() {
            return mock(MediaGarbageCollector.class);
        }
    }
}
