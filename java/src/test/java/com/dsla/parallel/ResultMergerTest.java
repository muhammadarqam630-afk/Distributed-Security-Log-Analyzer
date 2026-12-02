
package com.dsla.parallel;

import com.dsla.model.LogEntry;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ResultMergerTest {

    private LogEntry failedLog() {

        return new LogEntry(
                "2026-11-25 10:00:01",
                "192.168.1.10",
                "admin",
                "FAILED"
        );
    }

    private PartialAnalysisResult partial(
            int partitionId,
            int count) {

        List<LogEntry> logs = new ArrayList<>();

        for (int i = 0; i < count; i++) {

            logs.add(failedLog());
        }

        return PartialAnalysisResult.analyze(
                partitionId, logs
        );
    }

    @Test
    void shouldMergeRecordCounts() {

        var merged = ResultMerger.mergeStatistics(
                List.of(
                        partial(0, 2),
                        partial(1, 3)
                )
        );

        assertEquals(5, merged.totalLogs());

        assertEquals(5, merged.failedLogins());
    }

    @Test
    void shouldMergeFailureMaps() {

        var merged = ResultMerger.mergeStatistics(
                List.of(
                        partial(0, 2),
                        partial(1, 3)
                )
        );

        assertEquals(
                5,
                merged.failuresByIp()
                        .get("192.168.1.10")
        );

        assertEquals(
                5,
                merged.failuresByUsername()
                        .get("admin")
        );
    }

    @Test
    void shouldDetectThresholdAcrossPartitions() {

        var result = ResultMerger.merge(
                List.of(
                        partial(0, 2),
                        partial(1, 3)
                ),
                5
        );

        assertEquals(
                5,
                result.getSuspiciousIps()
                        .get("192.168.1.10")
        );
    }

    @Test
    void shouldRestorePartitionOrder() {

        LogEntry first = failedLog();

        LogEntry second = new LogEntry(
                "2026-11-25 10:00:02",
                "192.168.1.20",
                "user",
                "SUCCESS"
        );

        var p0 = PartialAnalysisResult.analyze(
                0, List.of(first)
        );

        var p1 = PartialAnalysisResult.analyze(
                1, List.of(second)
        );

        var merged = ResultMerger.mergeStatistics(
                List.of(p1, p0)
        );

        assertEquals(
                List.of(first, second),
                merged.records()
        );
    }

    @Test
    void shouldRejectDuplicatePartitions() {

        assertThrows(
                IllegalArgumentException.class,
                () -> ResultMerger.mergeStatistics(
                        List.of(
                                partial(0, 2),
                                partial(0, 3)
                        )
                )
        );
    }

    @Test
    void shouldRejectMissingPartitions() {

        assertThrows(
                IllegalArgumentException.class,
                () -> ResultMerger.mergeStatistics(
                        List.of(
                                partial(0, 2),
                                partial(2, 3)
                        )
                )
        );
    }

    @Test
    void shouldMergeEmptyResults() {

        var merged = ResultMerger.mergeStatistics(
                List.of()
        );

        assertEquals(0, merged.totalLogs());

        assertTrue(merged.failuresByIp().isEmpty());
    }
}
