package com.dsla;

import com.dsla.detection.ThreatDetector;
import com.dsla.model.SecurityAlert;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ParallelRuleEvaluationTest {
    @Test
    void preservesTheExactOrderOfFindingsAndSupportsIdempotentFinish() {
        var serial = sampleDetector().finish();
        var parallel = sampleDetector();
        var pool = Executors.newFixedThreadPool(3);
        try {
            var result = parallel.finishInParallel(pool);
            assertEquals(serial.getAlerts().stream().map(SecurityAlert::toString).toList(),
                    result.getAlerts().stream().map(SecurityAlert::toString).toList());
            assertSame(result, parallel.finishInParallel(pool));
            assertSame(result, parallel.finish());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void rejectedRulesLeaveTheDetectorReadyForACompleteRetry() {
        var detector = sampleDetector();
        var submitted = new AtomicInteger();
        assertThrows(RejectedExecutionException.class, () -> detector.finishInParallel(rule -> {
            if (submitted.incrementAndGet() > 1) {
                throw new RejectedExecutionException("Test rejects the second rule");
            }
            rule.run();
        }));

        assertEquals(sampleDetector().finish().getAlerts().stream().map(SecurityAlert::toString).toList(),
                detector.finish().getAlerts().stream().map(SecurityAlert::toString).toList());
    }

    private static ThreatDetector sampleDetector() {
        var detector = new ThreatDetector(2, Duration.ofMinutes(1));
        var time = LocalDateTime.of(2026, 1, 1, 0, 0);
        detector.processLog(time, "192.0.2.1", "alice", "FAILED");
        detector.processLog(time.plusSeconds(1), "192.0.2.1", "alice", "FAILED");
        detector.processLog(time.plusSeconds(2), "192.0.2.1", "alice", "SUCCESS");
        detector.processLog(time.plusSeconds(3), "192.0.2.1", "bob", "FAILED");
        detector.processLog(time.plusSeconds(4), "192.0.2.2", "alice", "FAILED");
        return detector;
    }
}
