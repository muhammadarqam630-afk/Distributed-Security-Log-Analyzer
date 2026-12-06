
package com.dsla.forkjoin;

import com.dsla.model.LogEntry;
import com.dsla.sequential.SequentialAnalyzer;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class ForkJoinPartialResultTest {

    private LogEntry log(String status) {

        return new LogEntry(
                "2026-12-06 10:00:00",
                "192.168.1.10",
                "admin",
                status
        );
    }

    @Test
    void shouldCreateEmptyResult() {

        var result = ForkJoinPartialResult.empty();

        assertEquals(0, result.totalLogs());
        assertEquals(0, result.validLogs());
        assertTrue(result.failuresByIp().isEmpty());
    }

    @Test
    void shouldCountSuccessfulRecords() {

        var result = ForkJoinPartialResult.analyzeRange(
                List.of(log("SUCCESS"), log("SUCCESS")),
                0, 2
        );

        assertEquals(2, result.successfulLogins());
        assertEquals(0, result.failedLogins());
    }

    @Test
    void shouldCountFailedRecords() {

        var result = ForkJoinPartialResult.analyzeRange(
                List.of(log("FAILED"), log("FAILED")),
                0, 2
        );

        assertEquals(2, result.failedLogins());

        assertEquals(
                Map.of("192.168.1.10", 2),
                result.failuresByIp()
        );

        assertEquals(
                Map.of("admin", 2),
                result.failuresByUsername()
        );
    }

    @Test
    void shouldNormalizeStatusCase() {

        var result = ForkJoinPartialResult.analyzeRange(
                List.of(log("failed"), log("success")),
                0, 2
        );

        assertEquals(1, result.failedLogins());
        assertEquals(1, result.successfulLogins());
    }

    @Test
    void shouldRejectInvalidTimestamp() {

        var invalid = new LogEntry(
                "2026-02-30 10:00:00",
                "192.168.1.10",
                "admin",
                "FAILED"
        );

        var result = ForkJoinPartialResult.analyzeRange(
                List.of(invalid), 0, 1
        );

        assertEquals(1, result.invalidLogs());
        assertEquals(0, result.failedLogins());
    }

    @Test
    void shouldCountNullRecordAsInvalid() {

        List<LogEntry> logs = Arrays.asList(
                log("SUCCESS"), null
        );

        var result = ForkJoinPartialResult.analyzeRange(
                logs, 0, 2
        );

        assertEquals(1, result.successfulLogins());
        assertEquals(1, result.invalidLogs());
    }

    @Test
    void shouldCountBlankIpAsInvalid() {

        var invalid = new LogEntry(
                "2026-12-06 10:00:00",
                " ",
                "admin",
                "FAILED"
        );

        var result = ForkJoinPartialResult.analyzeRange(
                List.of(invalid), 0, 1
        );

        assertEquals(1, result.invalidLogs());
    }

    @Test
    void shouldCountUnknownStatusAsInvalid() {

        var result = ForkJoinPartialResult.analyzeRange(
                List.of(log("UNKNOWN")), 0, 1
        );

        assertEquals(1, result.invalidLogs());
    }

    @Test
    void shouldProcessOnlyAssignedRange() {

        var logs = List.of(
                log("SUCCESS"),
                log("FAILED"),
                log("FAILED"),
                log("SUCCESS")
        );

        var result = ForkJoinPartialResult.analyzeRange(
                logs, 1, 3
        );

        assertEquals(2, result.totalLogs());
        assertEquals(2, result.failedLogins());
        assertEquals(0, result.successfulLogins());
    }

    @Test
    void shouldMergeIndependentResults() {

        var first = ForkJoinPartialResult.analyzeRange(
                List.of(log("FAILED")), 0, 1
        );

        var second = ForkJoinPartialResult.analyzeRange(
                List.of(log("FAILED"), log("SUCCESS")),
                0, 2
        );

        var merged = first.merge(second);

        assertEquals(3, merged.totalLogs());
        assertEquals(2, merged.failedLogins());
        assertEquals(1, merged.successfulLogins());

        assertEquals(
                Map.of("admin", 2),
                merged.failuresByUsername()
        );
    }

    @Test
    void shouldProtectResultMaps() {

        var mutable = new HashMap<String, Integer>();

        mutable.put("admin", 1);

        var result = new ForkJoinPartialResult(
                1, 0, 1, 0,
                Map.of("192.168.1.10", 1),
                mutable
        );

        mutable.put("admin", 99);

        assertEquals(
                1,
                result.failuresByUsername().get("admin")
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> result.failuresByUsername()
                        .put("root", 1)
        );
    }

    @Test
    void shouldRejectInconsistentCounts() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ForkJoinPartialResult(
                        10, 2, 0, 0,
                        Map.of(), Map.of()
                )
        );
    }

    @Test
    void shouldRejectInvalidRange() {

        assertThrows(
                IndexOutOfBoundsException.class,
                () -> ForkJoinPartialResult.analyzeRange(
                        List.of(log("SUCCESS")),
                        0, 2
                )
        );
    }

    @Test
    void shouldMatchSequentialStatistics() {

        var logs = List.of(
                log("SUCCESS"),
                log("FAILED"),
                log("UNKNOWN"),
                log("failed")
        );

        var sequential =
                new SequentialAnalyzer().analyze(logs);

        var parallel =
                ForkJoinPartialResult.analyzeRange(
                        logs, 0, logs.size()
                );

        assertEquals(
                sequential.getTotalLogs(),
                parallel.totalLogs()
        );

        assertEquals(
                sequential.getSuccessfulLogins(),
                parallel.successfulLogins()
        );

        assertEquals(
                sequential.getFailedLogins(),
                parallel.failedLogins()
        );

        assertEquals(
                sequential.getInvalidLogs(),
                parallel.invalidLogs()
        );

        assertEquals(
                sequential.getFailuresByIp(),
                parallel.failuresByIp()
        );

        assertEquals(
                sequential.getFailuresByUsername(),
                parallel.failuresByUsername()
        );
    }
}
