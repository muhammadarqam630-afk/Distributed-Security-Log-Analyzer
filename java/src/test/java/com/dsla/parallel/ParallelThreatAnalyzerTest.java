package com.dsla.parallel;

import com.dsla.benchmark.ResultValidator;
import com.dsla.detection.DetectionWindows;
import com.dsla.detection.LoginHours;
import com.dsla.model.LogEntry;
import com.dsla.mpi.MpiSecurity;
import com.dsla.reader.LogReader;
import com.dsla.sequential.SequentialAnalyzer;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalTime;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ParallelThreatAnalyzerTest {
    private static final DetectionWindows WINDOWS = DetectionWindows.uniform(Duration.ofMinutes(1));
    private static final LoginHours HOURS = new LoginHours(LocalTime.of(9, 0), LocalTime.of(17, 0));

    @Test
    void matchesSequentialAlertsAndFingerprintAcrossBatchSizes() throws Exception {
        var reader = new LogReader();
        var fixture = Path.of(getClass().getResource("/phase-13/advanced-scenarios.csv").toURI());
        var logs = new ArrayList<>(reader.readLogs(fixture.toString()));
        logs.add(null);
        logs.add(new LogEntry("invalid", "192.0.2.1", "malformed", "FAILED"));
        var reference = SequentialAnalyzer.withAdvancedDetection(2, WINDOWS, HOURS).analyze(logs, 1);

        for (int batchSize : List.of(1, 2, 5, 100)) {
            var parallel = new ParallelThreatAnalyzer(2, WINDOWS, HOURS, 4, batchSize).analyze(logs, 1);
            new ResultValidator().requireMatch(reference, parallel);
            assertEquals(MpiSecurity.digest(reference), MpiSecurity.digest(parallel));
        }
    }

    @Test
    void reconcilesSkewedAndUnsortedCorrelationsForSeveralWorkerLimits() throws Exception {
        var records = new ArrayList<LogEntry>();
        var base = LocalDateTime.of(2026, 1, 1, 8, 59);
        var timestamps = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss");
        for (int i = 0; i < 2048; i++) {
            String account = i % 4 == 0 ? "hot-account" : "user-" + i % 137;
            String source = "192.0.2." + (i % 6 == 0 ? 1 : 2 + i % 53);
            String status = i % 9 == 0 ? "SUCCESS" : "FAILED";
            records.add(new LogEntry(base.plusSeconds(i % 90).format(timestamps), source, account, status));
        }
        Collections.shuffle(records, new Random(42));
        var sequential = SequentialAnalyzer.withAdvancedDetection(4, WINDOWS, HOURS).analyze(records);

        for (int workers : List.of(1, 2, 4, 8)) {
            var candidate = new ParallelThreatAnalyzer(4, WINDOWS, HOURS, workers, 17).analyze(records, 0);
            new ResultValidator().requireMatch(sequential, candidate);
            assertEquals(MpiSecurity.digest(sequential), MpiSecurity.digest(candidate));
        }
    }

    @Test
    void preInterruptedAnalysisStopsEvenWithAnEmptyInput() {
        var analyzer = new ParallelThreatAnalyzer(2, WINDOWS, HOURS, 4, 1);
        Thread.currentThread().interrupt();
        try {
            assertThrows(InterruptedException.class, () -> analyzer.analyze(List.of(), 0));
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void keepsInputOrderForEqualTimestampsAcrossBatchBoundaries() throws Exception {
        String timestamp = "2026-01-01 10:00:00";
        var logs = List.of(
                new LogEntry(timestamp, "192.0.2.1", "alice", "FAILED"),
                new LogEntry(timestamp, "192.0.2.1", "alice", "FAILED"),
                new LogEntry(timestamp, "192.0.2.1", "alice", "SUCCESS"));
        var result = new ParallelThreatAnalyzer(2, WINDOWS, HOURS, 4, 1).analyze(logs, 0);

        assertTrue(result.getAlerts().stream()
                .anyMatch(alert -> "SUCCESS_AFTER_FAILURES".equals(alert.getRule())));
    }
}
