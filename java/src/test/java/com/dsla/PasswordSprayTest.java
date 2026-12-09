package com.dsla;

import com.dsla.detection.ThreatDetector;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordSprayTest {
    private static final LocalDateTime START = LocalDateTime.of(2026, 1, 1, 0, 0);
    private static final String SOURCE = "192.0.2.1";

    @Test
    void countsDistinctAccountsInAnInclusiveWindowEvenWhenLogsAreUnsorted() {
        var detector = new ThreatDetector(3, Duration.ofSeconds(60));
        detector.processLog(START.plusSeconds(60), SOURCE, "carol", "FAILED");
        detector.processLog(START, SOURCE, "alice", "FAILED");
        detector.processLog(START.plusSeconds(20), SOURCE, "alice", "FAILED");
        detector.processLog(START.plusSeconds(40), SOURCE, "bob", "FAILED");

        var alert = detector.finish().getAlerts().stream()
                .filter(candidate -> "PASSWORD_SPRAY".equals(candidate.getRule()))
                .findFirst().orElseThrow();
        assertEquals(SOURCE, alert.getTarget());
        assertEquals(3, alert.getFailedAttempts());
    }

    @Test
    void ignoresRepeatedTargetsSeparateSourcesAndExpiredAttempts() {
        var detector = new ThreatDetector(3, Duration.ofSeconds(60));
        detector.processLog(START, SOURCE, "alice", "FAILED");
        detector.processLog(START.plusSeconds(61), SOURCE, "bob", "FAILED");
        detector.processLog(START.plusSeconds(62), SOURCE, "bob", "FAILED");
        detector.processLog(START.plusSeconds(63), SOURCE, "carol", "FAILED");
        detector.processLog(START.plusSeconds(64), "192.0.2.2", "dave", "FAILED");

        assertTrue(detector.finish().getAlerts().stream()
                .noneMatch(alert -> "PASSWORD_SPRAY".equals(alert.getRule())));
    }
}
