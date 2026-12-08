package vn.io.ajarline.content.infrastructure;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;

/**
 * Provides a Clock bean for Article services.
 *
 * <p>Using an injected Clock instead of calling Instant.now() directly
 * allows the application to use real time and tests to use a fixed
 * or controlled time.</p>
 *
 * <p>The clock moves in whole microseconds, the precision of a PostgreSQL
 * timestamp. On Linux the system clock has nanoseconds, so without this a
 * response could show a time that differs from the stored one.</p>
 */
@Configuration(proxyBeanMethods = false)
public class ContentRuntimeConfiguration {

    @Bean
    Clock contentClock() {
        return Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));
    }
}
