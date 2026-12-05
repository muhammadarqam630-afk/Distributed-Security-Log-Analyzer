package com.dsla.concurrent;

import com.dsla.model.LogEntry;
import com.dsla.model.AnalysisResult;
import com.dsla.benchmark.ResultValidator;
import com.dsla.sequential.SequentialAnalyzer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(15)
class ConcurrentAnalysisResultTest {

    private LogEntry failedLog() {

        return new LogEntry(
            "2026-12-05 10:00:00",
            "203.0.113.50",
            "admin",
            "FAILED"
        );
    }

    private LogEntry successfulLog() {

        return new LogEntry(
            "2026-12-05 10:00:00",
            "192.168.1.10",
            "user1",
            "SUCCESS"
        );
    }

    @Test
    void emptyResultContainsZeroRecords() {

        ConcurrentAnalysisResult result =
                new ConcurrentAnalysisResult();

        assertEquals(0, result.getTotalLogs());

        assertEquals(0, result.getFailedLogins());

        assertTrue(result.getFailuresByIp().isEmpty());
    }

    @Test
    void recordsSuccessfulLogin() {

        ConcurrentAnalysisResult result =
                new ConcurrentAnalysisResult();

        result.record(0, successfulLog());

        assertEquals(1, result.getTotalLogs());

        assertEquals(1, result.getSuccessfulLogins());
    }

    @Test
    void recordsFailedLoginAndMaps() {

        ConcurrentAnalysisResult result =
                new ConcurrentAnalysisResult();

        result.record(0, failedLog());

        assertEquals(1, result.getFailedLogins());

        assertEquals(
            1,
            result.getFailuresByIp()
                  .get("203.0.113.50")
                  .intValue()
        );

        assertEquals(
            1,
            result.getFailuresByUsername()
                  .get("admin")
                  .intValue()
        );
    }

    @Test
    void recordsExternalInvalidLog() {

        ConcurrentAnalysisResult result =
                new ConcurrentAnalysisResult();

        result.recordInvalidLog();

        assertEquals(1, result.getTotalLogs());

        assertEquals(1, result.getInvalidLogs());
    }

    @Test
    void rejectsDuplicateRecordIndex() {

        ConcurrentAnalysisResult result =
                new ConcurrentAnalysisResult();

        result.record(0, failedLog());

        assertThrows(
            IllegalStateException.class,
            () -> result.record(0, failedLog())
        );

        assertEquals(1, result.getTotalLogs());
    }

    @Test
    void rejectsNegativeRecordIndex() {

        ConcurrentAnalysisResult result =
                new ConcurrentAnalysisResult();

        assertThrows(
            IllegalArgumentException.class,
            () -> result.record(-1, failedLog())
        );
    }

    @Test
    void restoresOriginalRecordOrder() {

        ConcurrentAnalysisResult result =
                new ConcurrentAnalysisResult();

        LogEntry first = failedLog();

        LogEntry second = successfulLog();

        result.record(1, second);

        result.record(0, first);

        assertEquals(
            List.of(first, second),
            result.getOrderedLogs()
        );
    }

    @Test
    void snapshotIsImmutableAndIndependent() {

        ConcurrentAnalysisResult result =
                new ConcurrentAnalysisResult();

        result.record(0, failedLog());

        ConcurrentAnalysisResult.Snapshot snapshot =
                result.snapshot();

        result.record(1, failedLog());

        assertEquals(1, snapshot.totalLogs());

        assertThrows(
            UnsupportedOperationException.class,

            () -> snapshot.failuresByIp()
                          .put("test", 100)
        );

        assertEquals(2, result.getTotalLogs());
    }

    @Test
    void concurrentUpdatesDoNotLoseRecords()
            throws Exception {

        ConcurrentAnalysisResult result =
                new ConcurrentAnalysisResult();

        ExecutorService pool =
                Executors.newFixedThreadPool(8);

        try {

            List<Future<?>> futures =
                    new ArrayList<>();

            for (int worker = 0; worker < 8; worker++) {

                final int start = worker * 1000;

                futures.add(
                    pool.submit(() -> {

                        for (int i = 0; i < 1000; i++) {

                            result.record(
                                start + i,
                                failedLog()
                            );
                        }
                    })
                );
            }

            for (Future<?> future : futures) {

                future.get();
            }

        } finally {

            pool.shutdownNow();
        }

        assertEquals(8000, result.getTotalLogs());

        assertEquals(8000, result.getFailedLogins());

        assertEquals(
            8000,
            result.getFailuresByIp()
                  .get("203.0.113.50")
                  .intValue()
        );

        assertEquals(
            8000,
            result.getOrderedLogs().size()
        );
    }

    @Test
    void finalResultMatchesSequentialAnalysis() {

        List<LogEntry> logs = List.of(
            failedLog(),
            failedLog(),
            failedLog(),
            failedLog(),
            failedLog(),
            successfulLog()
        );

        ConcurrentAnalysisResult concurrent =
                new ConcurrentAnalysisResult();

        for (int i = logs.size() - 1; i >= 0; i--) {

            concurrent.record(i, logs.get(i));
        }

        AnalysisResult sequential =
                new SequentialAnalyzer()
                    .analyze(logs);

        AnalysisResult parallel =
                concurrent.toAnalysisResult();

        assertTrue(
            new ResultValidator().matches(
                sequential,
                parallel
            )
        );
    }

    @Test
    void preservesExternalInvalidRecordCount() {

        ConcurrentAnalysisResult concurrent =
                new ConcurrentAnalysisResult();

        concurrent.record(0, successfulLog());

        concurrent.recordInvalidLog();

        concurrent.recordInvalidLog();

        AnalysisResult result =
                concurrent.toAnalysisResult();

        assertEquals(3, result.getTotalLogs());

        assertEquals(1, result.getSuccessfulLogins());

        assertEquals(2, result.getInvalidLogs());
    }
}