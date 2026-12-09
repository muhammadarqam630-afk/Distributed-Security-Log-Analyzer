package com.dsla;

import com.dsla.detection.DetectionWindows;
import com.dsla.detection.ThreatDetector;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DistributedBruteForceTest {
    private static final LocalDateTime START = LocalDateTime.of(2026, 1, 1, 0, 0);
    private static final String RULE = "DISTRIBUTED_BRUTE_FORCE";
    private static final DetectionWindows WINDOWS =
            new DetectionWindows(Duration.ofMinutes(1), Duration.ofMinutes(1), Duration.ofSeconds(30));

    @Test
    void detectsMultipleDistinctSourcesTargetingTheSameAccount() {
        var detector = ThreatDetector.withWindows(3, WINDOWS);
        detector.processLog(START.plusSeconds(30), "192.0.2.3", "alice", "FAILED");
        detector.processLog(START, "192.0.2.1", "alice", "FAILED");
        detector.processLog(START.plusSeconds(5), "192.0.2.1", "alice", "FAILED");
        detector.processLog(START.plusSeconds(20), "192.0.2.2", "alice", "FAILED");

        var alert = detector.finish().getAlerts().stream()
                .filter(candidate -> RULE.equals(candidate.getRule()))
                .findFirst().orElseThrow();
        assertEquals("alice", alert.getTarget());
        assertEquals(3, alert.getFailedAttempts());
    }

    @Test
    void excludesExpiredSourcesAndFailuresAgainstDifferentAccounts() {
        var detector = ThreatDetector.withWindows(3, WINDOWS);
        detector.processLog(START, "192.0.2.1", "alice", "FAILED");
        detector.processLog(START.plusSeconds(10), "192.0.2.4", "bob", "FAILED");
        detector.processLog(START.plusSeconds(30), "192.0.2.2", "alice", "FAILED");
        detector.processLog(START.plusSeconds(31), "192.0.2.3", "alice", "FAILED");

        assertTrue(detector.finish().getAlerts().stream()
                .noneMatch(alert -> RULE.equals(alert.getRule())));
    }
}
