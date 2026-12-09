package com.dsla;

import com.dsla.detection.DetectionWindows;
import com.dsla.detection.ThreatDetector;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DetectionWindowsTest {
    @Test
    void rejectsZeroAndNegativeWindowsForEachRule() {
        var valid = Duration.ofSeconds(30);
        assertThrows(IllegalArgumentException.class,
                () -> new DetectionWindows(Duration.ZERO, valid, valid));
        assertThrows(IllegalArgumentException.class,
                () -> new DetectionWindows(valid, Duration.ofSeconds(-1), valid));
        assertThrows(IllegalArgumentException.class,
                () -> new DetectionWindows(valid, valid, Duration.ZERO));
    }

    @Test
    void usesEachConfiguredWindowIndependently() {
        var windows = new DetectionWindows(Duration.ofSeconds(4), Duration.ofSeconds(20), Duration.ofSeconds(4));
        var detector = ThreatDetector.withWindows(2, windows);
        var start = LocalDateTime.of(2026, 1, 1, 0, 0);
        detector.processLog(start, "source-a", "alice", "FAILED");
        detector.processLog(start.plusSeconds(1), "source-a", "alice", "FAILED");
        detector.processLog(start.plusSeconds(5), "source-a", "alice", "SUCCESS");
        detector.processLog(start.plusSeconds(10), "source-a", "bob", "FAILED");
        detector.processLog(start.plusSeconds(15), "source-b", "bob", "FAILED");

        var correlationRules = detector.finish().getAlerts().stream()
                .filter(alert -> alert.getRiskScore().isPresent())
                .map(alert -> alert.getRule())
                .collect(Collectors.toSet());
        assertEquals(Set.of("PASSWORD_SPRAY"), correlationRules);
    }
}
