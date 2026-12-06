
package com.dsla.forkjoin;

import com.dsla.model.LogEntry;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;

import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(15)
class LogAnalysisTaskTest {

    private List<LogEntry> generateLogs(int count) {

        List<LogEntry> logs = new ArrayList<>();

        for (int i = 0; i < count; i++) {

            logs.add(new LogEntry(
                    "2026-12-06 10:00:00",
                    "192.168.1.10",
                    "admin",
                    i % 2 == 0 ? "SUCCESS" : "FAILED"
            ));
        }

        return logs;
    }

    private record Run(
            ForkJoinPartialResult result,
            ForkJoinTaskStatistics.Snapshot statistics) {
    }

    private Run execute(
            int count,
            int threshold,
            int parallelism)
            throws InterruptedException {

        List<LogEntry> logs = generateLogs(count);

        var statistics =
                new ForkJoinTaskStatistics();

        var cancelled =
                new AtomicBoolean(false);

        ForkJoinPool pool =
                new ForkJoinPool(parallelism);

        try {

            var task = new LogAnalysisTask(
                    logs,
                    0,
                    logs.size(),
                    threshold,
                    0,
                    statistics,
                    cancelled
            );

            var result = pool.invoke(task);

            return new Run(
                    result,
                    statistics.snapshot()
            );

        } finally {

            pool.shutdownNow();

            assertTrue(
                    pool.awaitTermination(
                            5, TimeUnit.SECONDS
                    )
            );
        }
    }

    @Test
    void shouldAnalyzeSingleLeaf()
            throws InterruptedException {

        var run = execute(10, 20, 4);

        assertEquals(10, run.result().totalLogs());
        assertEquals(1, run.statistics().totalTasks());
        assertEquals(1, run.statistics().leafTasks());
        assertEquals(0, run.statistics().maximumDepth());

        assertTrue(run.statistics().isConsistent());
    }

    @Test
    void shouldRecursivelySplit112Records()
            throws InterruptedException {

        var run = execute(112, 28, 4);

        assertEquals(7, run.statistics().totalTasks());
        assertEquals(4, run.statistics().leafTasks());
        assertEquals(3, run.statistics().splitTasks());
        assertEquals(2, run.statistics().maximumDepth());

        assertEquals(112, run.result().totalLogs());
        assertTrue(run.statistics().isConsistent());
    }

    @Test
    void shouldHandleUnevenDataset()
            throws InterruptedException {

        var run = execute(113, 28, 4);

        assertEquals(113, run.result().totalLogs());

        assertEquals(
                113,
                run.statistics().processedRecords()
        );

        assertTrue(
                run.statistics().maximumLeafSize() <= 28
        );

        assertTrue(run.statistics().isConsistent());
    }

    @Test
    void shouldSupportThresholdOne()
            throws InterruptedException {

        var run = execute(16, 1, 4);

        assertEquals(31, run.statistics().totalTasks());
        assertEquals(16, run.statistics().leafTasks());
        assertEquals(4, run.statistics().maximumDepth());

        assertTrue(run.statistics().isConsistent());
    }

    @Test
    void shouldSupportSingleWorker()
            throws InterruptedException {

        var run = execute(100, 10, 1);

        assertEquals(100, run.result().totalLogs());

        assertEquals(
                1,
                run.statistics().participatingWorkers()
        );
    }

    @Test
    void shouldHandleEmptyDataset()
            throws InterruptedException {

        var run = execute(0, 10, 2);

        assertEquals(0, run.result().totalLogs());
        assertEquals(1, run.statistics().leafTasks());
        assertTrue(run.statistics().isConsistent());
    }

    @Test
    void shouldPreserveFailureMaps()
            throws InterruptedException {

        var run = execute(100, 8, 4);

        assertEquals(50, run.result().failedLogins());

        assertEquals(
                50,
                run.result().failuresByIp()
                        .get("192.168.1.10")
        );

        assertEquals(
                50,
                run.result().failuresByUsername()
                        .get("admin")
        );
    }

    @Test
    void shouldMatchDirectAnalysis()
            throws InterruptedException {

        var logs = generateLogs(1025);

        var expected =
                ForkJoinPartialResult.analyzeRange(
                        logs, 0, logs.size()
                );

        var run = execute(1025, 32, 8);

        assertEquals(expected, run.result());
    }

    @Test
    void shouldRejectInvalidThreshold() {

        var logs = generateLogs(10);

        assertThrows(
                IllegalArgumentException.class,
                () -> new LogAnalysisTask(
                        logs,
                        0, 10, 0, 0,
                        new ForkJoinTaskStatistics(),
                        new AtomicBoolean()
                )
        );
    }

    @Test
    void shouldRespectCancellationSignal()
            throws InterruptedException {

        var logs = generateLogs(10);

        var task = new LogAnalysisTask(
                logs,
                0, 10, 2, 0,
                new ForkJoinTaskStatistics(),
                new AtomicBoolean(true)
        );

        ForkJoinPool pool = new ForkJoinPool(2);

        try {

            assertThrows(
                    CancellationException.class,
                    () -> pool.invoke(task)
            );

        } finally {

            pool.shutdownNow();

            assertTrue(
                    pool.awaitTermination(
                            5, TimeUnit.SECONDS
                    )
            );
        }
    }
}
