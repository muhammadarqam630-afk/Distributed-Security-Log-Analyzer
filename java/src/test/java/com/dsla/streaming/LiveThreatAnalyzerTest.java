package com.dsla.streaming;

import com.dsla.parser.AuthenticationLogDecoder.Attempt;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;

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

    private static Attempt failure(int second) {
        return new Attempt(START.plusSeconds(second), "192.0.2.1", "alice", "FAILED");
    }
}
