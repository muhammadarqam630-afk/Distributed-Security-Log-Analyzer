package com.dsla.streaming;

import com.dsla.detection.DetectionWindows;
import com.dsla.detection.LoginHours;
import com.dsla.parser.AuthenticationLogDecoder.Attempt;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

class LiveThreatAnalyzerTest {
    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 10, 0, 0);

    @Test
    void alertsAtThresholdAndCanRearmAfterExpiry() {
        var detector = new LiveThreatAnalyzer(2, Duration.ofSeconds(60), 20);
        assertTrue(detector.accept(failure(0)).alerts().isEmpty());
        assertEquals(1, detector.accept(failure(60)).alerts().size());
        assertTrue(detector.accept(failure(60)).alerts().isEmpty());
        assertTrue(detector.accept(failure(122)).alerts().isEmpty());
        assertEquals(1, detector.accept(failure(123)).alerts().size());
    }

    @Test
    void lateEventsAreReportedAndDoNotChangeTheWindow() {
        var detector = new LiveThreatAnalyzer(2, Duration.ofSeconds(60), 20);
        detector.accept(failure(10));
        var late = detector.accept(failure(9));
        assertTrue(late.late());
        assertTrue(late.alerts().isEmpty());
        assertEquals(1, detector.accept(failure(11)).alerts().size());
    }

    @Test
    void correlatesDistinctAccountsAndSourcesWithoutCountingDuplicates() {
        var detector = new LiveThreatAnalyzer(2, Duration.ofSeconds(60), 20);
        detector.accept(failure(0));
        var duplicate = detector.accept(failure(1));
        assertEquals("BRUTE_FORCE_BURST", duplicate.alerts().get(0).getRule());
        assertEquals(1, duplicate.alerts().size());
        var spray = detector.accept(new Attempt(START.plusSeconds(2), "192.0.2.1", "bob", "FAILED"));
        assertEquals("PASSWORD_SPRAY", spray.alerts().get(0).getRule());
        assertEquals(60, spray.alerts().get(0).getRiskScore().orElseThrow());
        var distributed = detector.accept(new Attempt(START.plusSeconds(3), "192.0.2.2", "alice", "FAILED"));
        assertEquals("DISTRIBUTED_BRUTE_FORCE", distributed.alerts().get(0).getRule());
    }

    @Test
    void successfulLoginConsumesOnlyItsOwnRecoveryWindow() {
        var detector = new LiveThreatAnalyzer(2, Duration.ofSeconds(60), 20);
        detector.accept(failure(0));
        detector.accept(failure(1));
        assertTrue(detector.accept(new Attempt(START.plusSeconds(2), "other", "alice", "SUCCESS"))
                .alerts().isEmpty());
        var success = new Attempt(START.plusSeconds(3), "192.0.2.1", "alice", "SUCCESS");
        var alert = detector.accept(success).alerts().get(0);
        assertEquals("SUCCESS_AFTER_FAILURES", alert.getRule());
        assertTrue(detector.accept(success).alerts().isEmpty());
    }

    @Test
    void parallelBatchesPreserveTheSerialAlertSequence() {
        var events = List.of(failure(0), failure(1),
                new Attempt(START.plusSeconds(2), "192.0.2.1", "bob", "FAILED"),
                failure(1),
                new Attempt(START.plusSeconds(3), "192.0.2.1", "alice", "SUCCESS"));
        var serial = new LiveThreatAnalyzer(2, Duration.ofMinutes(1), 20);
        var expected = events.stream().map(serial::accept).map(Object::toString).toList();
        var parallel = new LiveThreatAnalyzer(2, Duration.ofMinutes(1), 20);
        var workers = Executors.newFixedThreadPool(3);
        try {
            var actual = parallel.acceptBatch(events, workers).stream().map(Object::toString).toList();
            assertEquals(expected, actual);
        } finally {
            workers.shutdownNow();
        }
    }

    @Test
    void expiresEachCorrelationRuleUsingItsOwnWindow() {
        var windows = new DetectionWindows(Duration.ofSeconds(3), Duration.ofSeconds(2),
                Duration.ofSeconds(10));
        var detector = new LiveThreatAnalyzer(2, Duration.ofMinutes(1), 20, windows);
        detector.accept(failure(0));
        detector.accept(failure(1));
        assertTrue(detector.accept(new Attempt(START.plusSeconds(4), "192.0.2.1", "bob", "FAILED"))
                .alerts().isEmpty());
        assertTrue(detector.accept(new Attempt(START.plusSeconds(5), "192.0.2.1", "alice", "SUCCESS"))
                .alerts().isEmpty());
        var result = detector.accept(new Attempt(START.plusSeconds(6), "192.0.2.2", "alice", "FAILED"));
        assertEquals("DISTRIBUTED_BRUTE_FORCE", result.alerts().get(0).getRule());
    }

    @Test
    void supportsOvernightLoginHoursAndEmitsOnlyForSuccess() {
        var window = Duration.ofMinutes(1);
        var hours = new LoginHours(LocalTime.of(22, 0), LocalTime.of(6, 0));
        var detector = new LiveThreatAnalyzer(2, window, 20, DetectionWindows.uniform(window), hours);
        assertTrue(detector.accept(new Attempt(START, "ip", "alice", "SUCCESS")).alerts().isEmpty());
        assertTrue(detector.accept(new Attempt(START.plusHours(6), "ip", "alice", "FAILED")).alerts().isEmpty());
        var alerts = detector.accept(new Attempt(START.plusHours(6), "ip", "alice", "SUCCESS")).alerts();
        assertEquals("UNUSUAL_LOGIN_TIME", alerts.get(0).getRule());
    }

    private static Attempt failure(int second) {
        return new Attempt(START.plusSeconds(second), "192.0.2.1", "alice", "FAILED");
    }
}
