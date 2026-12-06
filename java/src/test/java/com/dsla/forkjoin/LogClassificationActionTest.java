
package com.dsla.forkjoin;

import com.dsla.model.LogEntry;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.List;
import java.util.Arrays;

import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(15)
class LogClassificationActionTest {

    private LogEntry log(String status) {

        return new LogEntry(
                "2026-12-06 10:00:00",
                "192.168.1.10",
                "admin",
                status
        );
    }

    private List<LogEntry> dataset() {

        return List.of(
                log("SUCCESS"),
                log("FAILED"),
                log("FAILED"),
                log("SUCCESS"),
                log("UNKNOWN"),
                log("SUCCESS"),
                log("FAILED"),
                log("SUCCESS")
        );
    }

    private record Run(
            int[] classifications,
            ForkJoinTaskStatistics.Snapshot statistics) {
    }

    private Run execute(
            List<LogEntry> logs,
            int parallelism,
            int threshold)
            throws InterruptedException {

        int[] output = new int[logs.size()];

        var statistics =
                new ForkJoinTaskStatistics();

        var cancelled =
                new AtomicBoolean(false);

        ForkJoinPool pool =
                new ForkJoinPool(parallelism);

        try {

            pool.invoke(
                    new LogClassificationAction(
                            logs,
                            output,
                            0,
                            logs.size(),
                            threshold,
                            0,
                            statistics,
                            cancelled
                    )
            );

            return new Run(
                    output,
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
    void shouldClassifyEveryRecord()
            throws InterruptedException {

        var result = execute(dataset(), 4, 2);

        assertArrayEquals(
                new int[]{1, -1, -1, 1, 0, 1, -1, 1},
                result.classifications()
        );
    }

    @Test
    void shouldHandleSingleWorker()
            throws InterruptedException {

        var result = execute(dataset(), 1, 2);

        assertEquals(
                1,
                result.statistics().participatingWorkers()
        );
    }

    @Test
    void shouldHandleSingleLeaf()
            throws InterruptedException {

        var result = execute(dataset(), 4, 100);

        assertEquals(
                1,
                result.statistics().totalTasks()
        );

        assertEquals(
                0,
                result.statistics().maximumDepth()
        );
    }

    @Test
    void shouldHandleThresholdOne()
            throws InterruptedException {

        var result = execute(dataset(), 4, 1);

        assertEquals(
                15,
                result.statistics().totalTasks()
        );

        assertEquals(
                8,
                result.statistics().leafTasks()
        );

        assertEquals(
                3,
                result.statistics().maximumDepth()
        );
    }

    @Test
    void shouldHandleEmptyDataset()
            throws InterruptedException {

        var result = execute(List.of(), 2, 1);

        assertEquals(
                0,
                result.classifications().length
        );

        assertEquals(
                1,
                result.statistics().leafTasks()
        );
    }

    @Test
    void shouldClassifyNullRecordAsInvalid()
            throws InterruptedException {

        var result = execute(
                Arrays.asList(log("SUCCESS"), null),
                2,
                1
        );

        assertArrayEquals(
                new int[]{1, 0},
                result.classifications()
        );
    }

    @Test
    void shouldPreserveOriginalOrder()
            throws InterruptedException {

        var logs = dataset();

        var result = execute(logs, 8, 1);

        for (int i = 0; i < logs.size(); i++) {

            assertEquals(
                    LogClassificationAction.classifyRecord(
                            logs.get(i)
                    ),
                    result.classifications()[i]
            );
        }
    }

    @Test
    void shouldModifyOnlyAssignedRange()
            throws InterruptedException {

        int[] output = {99, 99, 99, 99};

        var logs = List.of(
                log("SUCCESS"),
                log("FAILED"),
                log("FAILED"),
                log("SUCCESS")
        );

        ForkJoinPool pool = new ForkJoinPool(2);

        try {

            pool.invoke(
                    new LogClassificationAction(
                            logs,
                            output,
                            1, 3, 1, 0,
                            new ForkJoinTaskStatistics(),
                            new AtomicBoolean()
                    )
            );

            assertArrayEquals(
                    new int[]{99, -1, -1, 99},
                    output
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
    void shouldRejectIncorrectArraySize() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new LogClassificationAction(
                        dataset(),
                        new int[1],
                        0, 8, 2, 0,
                        new ForkJoinTaskStatistics(),
                        new AtomicBoolean()
                )
        );
    }

    @Test
    void shouldRejectInvalidThreshold() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new LogClassificationAction(
                        dataset(),
                        new int[8],
                        0, 8, 0, 0,
                        new ForkJoinTaskStatistics(),
                        new AtomicBoolean()
                )
        );
    }

    @Test
    void shouldRespectCancellationSignal()
            throws InterruptedException {

        var task = new LogClassificationAction(
                dataset(),
                new int[8],
                0, 8, 2, 0,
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

    @Test
    void shouldProduceConsistentTaskStatistics()
            throws InterruptedException {

        var result = execute(dataset(), 4, 2);

        assertEquals(
                8,
                result.statistics().processedRecords()
        );

        assertEquals(
                7,
                result.statistics().totalTasks()
        );

        assertTrue(
                result.statistics().isConsistent()
        );
    }
}
