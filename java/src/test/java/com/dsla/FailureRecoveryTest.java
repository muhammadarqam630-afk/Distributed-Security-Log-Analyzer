package com.dsla;

import com.dsla.detection.ThreatDetector;
import com.dsla.model.LogEntry;
import com.dsla.model.SecurityAlert;
import com.dsla.sequential.SequentialAnalyzer;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FailureRecoveryTest {
    private static final LocalDateTime START = LocalDateTime.of(2026, 1, 1, 0, 0);

    private static final Duration WINDOW = Duration.ofMinutes(1);

    @Test
    void detectsAnOutOfOrderSuccessAtTheWindowBoundary() {
        var detector = new ThreatDetector(2, Duration.ofMinutes(1));
        detector.processLog(START.plusSeconds(60), "192.0.2.1", "alice", "SUCCESS");
        detector.processLog(START.plusSeconds(1), "192.0.2.1", "alice", "FAILED");
        detector.processLog(START, "192.0.2.1", "alice", "FAILED");

        assertEquals(1, recoveryAlerts(detector));
        assertEquals(1, recoveryAlerts(detector));
    }

    @Test
    void separatesSourcesAndIgnoresExpiredFailures() {
        var detector = new ThreatDetector(2, Duration.ofMinutes(1));
        detector.processLog(START, "192.0.2.1", "alice", "FAILED");
        detector.processLog(START.plusSeconds(1), "192.0.2.2", "alice", "FAILED");
        detector.processLog(START.plusSeconds(2), "192.0.2.1", "bob", "FAILED");
        detector.processLog(START.plusSeconds(61), "192.0.2.1", "alice", "FAILED");
        detector.processLog(START.plusSeconds(62), "192.0.2.1", "alice", "SUCCESS");

        assertEquals(0, recoveryAlerts(detector));
    }

    @Test
    void sequentialAnalyzerEnablesRecoveryOnlyWhenConfigured() {
        var logs = List.of(
                new LogEntry("2026-01-01 00:00:00", "192.0.2.1", "alice", "failed"),
                new LogEntry("2026-01-01 00:00:01", "192.0.2.1", "alice", "failed"),
                new LogEntry("2026-01-01 00:00:02", "192.0.2.1", "alice", "success"));

        var standard = new SequentialAnalyzer(2).analyze(logs);
        var advanced = new SequentialAnalyzer(2, WINDOW).analyze(logs);

        assertEquals(0, standard.getAlerts().stream()
                .filter(alert -> "SUCCESS_AFTER_FAILURES".equals(alert.getRule())).count());
        var alert = advanced.getAlerts().stream()
                .filter(candidate -> "SUCCESS_AFTER_FAILURES".equals(candidate.getRule()))
                .findFirst().orElseThrow();
        assertEquals("192.0.2.1 | alice", alert.getTarget());
        assertEquals(2, alert.getFailedAttempts());
        assertEquals(1, advanced.getSuccessfulLogins());
    }

    private static long recoveryAlerts(ThreatDetector detector) {
        return detector.finish().getAlerts().stream()
                .map(SecurityAlert::getRule)
                .filter("SUCCESS_AFTER_FAILURES"::equals)
                .count();
    }
}
