package com.dsla.streaming;

import org.junit.jupiter.api.Test;
import java.nio.file.Path;
import java.time.Duration;
import static org.junit.jupiter.api.Assertions.*;

class MonitorConfigurationBoundaryTest {
    private final Path file = Path.of("auth.csv");
    private final Duration window = Duration.ofSeconds(60);

    @Test
    void acceptsMaximumCapacityAndRejectsTheNextValue() {
        assertDoesNotThrow(() -> new MonitorConfiguration(file, 1, window, 1_000_000, 65_536,
                Duration.ofSeconds(10)));
        assertThrows(IllegalArgumentException.class, () ->
                new MonitorConfiguration(file, 1, window, 1_000_001, 65_536, Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class, () ->
                new MonitorConfiguration(file, 1, window, 1_000_000, 65_537, Duration.ofSeconds(1)));
    }

    @Test
    void requiresThresholdCapacityAndAPositiveBoundedPollInterval() {
        assertThrows(IllegalArgumentException.class, () ->
                new MonitorConfiguration(file, 2, window, 1, 1, Duration.ofMillis(1)));
        assertThrows(IllegalArgumentException.class, () ->
                new MonitorConfiguration(file, 1, window, 1, 1, Duration.ofNanos(999_999)));
        assertThrows(IllegalArgumentException.class, () ->
                new MonitorConfiguration(file, 1, window, 1, 1, Duration.ofSeconds(10).plusNanos(1)));
    }
}
