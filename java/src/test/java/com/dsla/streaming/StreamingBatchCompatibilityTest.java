package com.dsla.streaming;

import com.dsla.detection.ThreatDetector;
import com.dsla.model.SecurityAlert;
import com.dsla.parser.AuthenticationLogDecoder.Attempt;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StreamingBatchCompatibilityTest {
    @Test
    void sharedRuleFindingsMatchTheBatchDetectorForAnOrderedFixture() {
        var at = LocalDateTime.of(2026, 12, 10, 0, 0);
        var events = List.of(
                new Attempt(at, "192.0.2.1", "alice", "FAILED"),
                new Attempt(at.plusSeconds(1), "192.0.2.1", "alice", "FAILED"),
                new Attempt(at.plusSeconds(2), "192.0.2.1", "bob", "FAILED"),
                new Attempt(at.plusSeconds(3), "192.0.2.2", "alice", "FAILED"),
                new Attempt(at.plusSeconds(4), "192.0.2.1", "alice", "SUCCESS"));
        var window = Duration.ofSeconds(60);
        var batch = new ThreatDetector(2, window);
        events.forEach(event -> batch.processLog(event.timestamp(), event.ip(), event.username(), event.status()));
        var shared = Set.of("BRUTE_FORCE_BURST", "PASSWORD_SPRAY", "DISTRIBUTED_BRUTE_FORCE", "SUCCESS_AFTER_FAILURES");
        var expected = batch.finish().getAlerts().stream()
                .filter(alert -> shared.contains(alert.getRule()))
                .map(StreamingBatchCompatibilityTest::fingerprint).collect(Collectors.toSet());

        var live = new LiveThreatAnalyzer(2, window, 100);
        var actual = live.acceptBatch(events, Runnable::run).stream()
                .flatMap(result -> result.alerts().stream())
                .map(StreamingBatchCompatibilityTest::fingerprint).collect(Collectors.toSet());
        assertEquals(4, expected.size());
        assertEquals(expected, actual);
    }

    private static String fingerprint(SecurityAlert alert) {
        return String.join("|", alert.getRule(), alert.getTarget(), alert.getSeverity(),
                Integer.toString(alert.getFailedAttempts()), alert.getRiskScore().toString());
    }
}
