package vn.io.ajarline.content.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;

class ContentRuntimeConfigurationTest {

    @Test
    void contentClock_ShouldGiveWholeMicroseconds_WhenTheSystemClockHasNanoseconds() {
        Clock clock = new ContentRuntimeConfiguration().contentClock();

        for (int i = 0; i < 1_000; i++) {
            Instant now = clock.instant();
            assertThat(now).isEqualTo(now.truncatedTo(ChronoUnit.MICROS));
        }
    }
}
