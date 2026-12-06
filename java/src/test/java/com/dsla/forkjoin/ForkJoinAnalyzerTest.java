
package com.dsla.forkjoin;

import com.dsla.model.LogEntry;
import com.dsla.sequential.SequentialAnalyzer;
import com.dsla.benchmark.ResultValidator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(30)
class ForkJoinAnalyzerTest {

    private LogEntry log(
            int second,
            String ip,
            String username,
            String status) {

        return new LogEntry(
                String.format(
                        Locale.ROOT,
                        "2026-12-06 10:00:%02d",
                        second
                ),
                ip,
                username,
                status
        );
    }

    private List<LogEntry> dataset(int size) {

        List<LogEntry> logs =
                new ArrayList<>();

        for (int i = 0; i < size; i++) {

            logs.add(
                    log(
                            i % 60,
                            "192.168.1." + (i % 20 + 1),
                            "user" + (i % 50),
                            i % 5 == 0
                                    ? "FAILED"
                                    : "SUCCESS"
                    )
            );
        }

        return logs;
    }

    private void verify(
            List<LogEntry> logs,
            int parallelism,
            int threshold,
            int invalidRecords,
            int failureThreshold)
            throws InterruptedException {

        var analyzer =
                new ForkJoinAnalyzer(
                        parallelism,
                        threshold,
                        failureThreshold
                );

        var expected =
                new SequentialAnalyzer(
                        failureThreshold
                ).analyze(
                        logs,
                        invalidRecords
                );

        var actual =
                analyzer.execute(
                        logs,
                        invalidRecords
                );

        var differences =
                new ResultValidator().compare(
                        expected,
                        actual.securityResult()
                );

        assertTrue(
                differences.isEmpty(),
                differences.toString()
        );

        assertTrue(actual.poolTerminated());

        assertTrue(
                actual.taskStatistics().isConsistent()
        );

        assertEquals(
                logs.size(),
                actual.partialResult().totalLogs()
        );

        assertEquals(
                logs.size(),
                actual.taskStatistics().processedRecords()
        );

        assertTrue(
                actual.taskStatistics().maximumLeafSize()
                        <= threshold
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 4, 8})
    void shouldPreserveResultsAcrossParallelism(
            int parallelism)
            throws InterruptedException {

        verify(
                dataset(112),
                parallelism,
                16,
                0,
                5
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 4, 16, 128, 1024})
    void shouldPreserveResultsAcrossThresholds(
            int threshold)
            throws InterruptedException {

        verify(
                dataset(112),
                4,
                threshold,
                0,
                5
        );
    }

    @Test
    void shouldHandleEmptyDataset()
            throws InterruptedException {

        verify(
                List.of(),
                4, 16, 0, 5
        );
    }

    @Test
    void shouldHandleSingleRecord()
            throws InterruptedException {

        verify(
                dataset(1),
                8, 1, 0, 5
        );
    }

    @Test
    void shouldHandleLargeDataset()
            throws InterruptedException {

        verify(
                dataset(10000),
                8, 256, 0, 5
        );
    }

    @Test
    void shouldPreserveInvalidRecordCount()
            throws InterruptedException {

        verify(
                dataset(100),
                4, 16, 3, 5
        );
    }

    @Test
    void shouldHandleNullRecords()
            throws InterruptedException {

        var logs = Arrays.asList(
                log(
                        0,
                        "192.168.1.1",
                        "admin",
                        "SUCCESS"
                ),
                null
        );

        verify(logs, 4, 1, 0, 5);
    }

    @Test
    void shouldHandleMalformedRecords()
            throws InterruptedException {

        var logs = List.of(
                new LogEntry(
                        "invalid-date",
                        "192.168.1.1",
                        "admin",
                        "FAILED"
                ),
                log(
                        0,
                        "192.168.1.1",
                        "admin",
                        "UNKNOWN"
                ),
                log(
                        0,
                        "192.168.1.1",
                        "admin",
                        "SUCCESS"
                )
        );

        verify(logs, 4, 1, 0, 5);
    }

    @Test
    void shouldPreserveCrossTaskBruteForce()
            throws InterruptedException {

        List<LogEntry> logs =
                new ArrayList<>();

        for (int i = 0; i < 6; i++) {

            logs.add(
                    log(
                            i,
                            "192.168.1.10",
                            "admin",
                            "FAILED"
                    )
            );
        }

        verify(logs, 4, 1, 0, 5);

        var result =
                new ForkJoinAnalyzer(4, 1)
                        .execute(logs);

        assertTrue(
                result.securityResult()
                        .getSuspiciousIps()
                        .containsKey("192.168.1.10")
        );
    }

    @Test
    void shouldPreserveDistributedAttack()
            throws InterruptedException {

        List<LogEntry> logs =
                new ArrayList<>();

        for (int i = 0; i < 10; i++) {

            logs.add(
                    log(
                            i,
                            "192.168.1." + (i + 1),
                            "admin",
                            "FAILED"
                    )
            );
        }

        verify(logs, 4, 2, 0, 5);
    }

    @Test
    void shouldPreservePasswordSpraying()
            throws InterruptedException {

        List<LogEntry> logs =
                new ArrayList<>();

        for (int i = 0; i < 10; i++) {

            logs.add(
                    log(
                            i,
                            "192.168.1.10",
                            "user" + i,
                            "FAILED"
                    )
            );
        }

        verify(logs, 4, 2, 0, 5);
    }

    @Test
    void shouldSupportCustomFailureThreshold()
            throws InterruptedException {

        verify(
                dataset(100),
                4, 8, 0, 3
        );
    }

    @Test
    void shouldRejectNegativeReaderInvalidCount() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ForkJoinAnalyzer(4, 16)
                        .execute(dataset(10), -1)
        );
    }

    @Test
    void shouldExposeTaskStatistics()
            throws InterruptedException {

        var execution =
                new ForkJoinAnalyzer(4, 28)
                        .execute(dataset(112));

        assertEquals(
                7,
                execution.taskStatistics().totalTasks()
        );

        assertEquals(
                4,
                execution.taskStatistics().leafTasks()
        );

        assertEquals(
                2,
                execution.taskStatistics().maximumDepth()
        );
    }

    @Test
    void shouldExposeWorkStealingStatistics()
            throws InterruptedException {

        var execution =
                new ForkJoinAnalyzer(4, 16)
                        .execute(dataset(1000));

        assertTrue(
                execution.estimatedStealCount() >= 0
        );

        assertTrue(
                execution.participatingWorkers() >= 1
        );
    }

    @Test
    void shouldExposePerformanceMeasurements()
            throws InterruptedException {

        var execution =
                new ForkJoinAnalyzer(4, 16)
                        .execute(dataset(100));

        assertTrue(
                execution.totalExecutionNanos() >= 0
        );

        assertTrue(
                execution.globalDetectionNanos() >= 0
        );

        assertTrue(
                execution.recursiveExecutionMilliseconds()
                        >= 0
        );
    }

    @Test
    void shouldClassifyRecordsInOriginalOrder()
            throws InterruptedException {

        var logs = dataset(100);

        var result =
                new ForkJoinAnalyzer(4, 8)
                        .classify(logs);

        assertEquals(100, result.length);

        for (int i = 0; i < logs.size(); i++) {

            assertEquals(
                    LogClassificationAction.classifyRecord(
                            logs.get(i)
                    ),
                    result[i]
            );
        }
    }

    @Test
    void shouldProtectClassificationArray()
            throws InterruptedException {

        var result =
                new ForkJoinAnalyzer(4, 2)
                        .classifyWithStatistics(
                                dataset(10)
                        );

        int original =
                result.classifications()[0];

        int[] copy =
                result.classifications();

        copy[0] = 999;

        assertEquals(
                original,
                result.classifications()[0]
        );
    }

    @Test
    void shouldTerminateClassificationPool()
            throws InterruptedException {

        var result =
                new ForkJoinAnalyzer(4, 8)
                        .classifyWithStatistics(
                                dataset(100)
                        );

        assertTrue(
                result.poolExecution().poolTerminated()
        );

        assertTrue(
                result.taskStatistics().isConsistent()
        );
    }

    @Test
    void shouldSupportRepeatedExecution()
            throws InterruptedException {

        var analyzer =
                new ForkJoinAnalyzer(4, 8);

        for (int i = 0; i < 10; i++) {

            var result =
                    analyzer.execute(dataset(128));

            assertEquals(
                    128,
                    result.partialResult().totalLogs()
            );

            assertTrue(result.poolTerminated());
        }
    }

    @Test
    void shouldPreserveCallerInterruption() {

        Thread.currentThread().interrupt();

        try {

            assertThrows(
                    InterruptedException.class,
                    () -> new ForkJoinAnalyzer(4, 16)
                            .execute(dataset(100))
            );

            assertTrue(
                    Thread.currentThread().isInterrupted()
            );

        } finally {

            Thread.interrupted();
        }
    }
}
