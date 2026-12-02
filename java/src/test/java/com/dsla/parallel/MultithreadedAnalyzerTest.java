
package com.dsla.parallel;

import com.dsla.model.LogEntry;
import com.dsla.model.AnalysisResult;
import com.dsla.sequential.SequentialAnalyzer;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class MultithreadedAnalyzerTest {

    private LogEntry log(
            int second,
            String ip,
            String username,
            String status) {

        return new LogEntry(
                String.format(
                        Locale.ROOT,
                        "2026-11-25 10:00:%02d",
                        second
                ),
                ip,
                username,
                status
        );
    }

    private List<LogEntry> createLogs() {

        List<LogEntry> logs = new ArrayList<>();

        for (int i = 0; i < 20; i++) {

            logs.add(log(
                    i,
                    "192.168.1." + (i % 3 + 1),
                    "user" + (i % 4),
                    i % 5 == 0 ? "SUCCESS" : "FAILED"
            ));
        }

        return logs;
    }

    private void assertSameResults(
            AnalysisResult expected,
            AnalysisResult actual) {

        assertEquals(
                expected.getTotalLogs(),
                actual.getTotalLogs()
        );

        assertEquals(
                expected.getSuccessfulLogins(),
                actual.getSuccessfulLogins()
        );

        assertEquals(
                expected.getFailedLogins(),
                actual.getFailedLogins()
        );

        assertEquals(
                expected.getFailuresByIp(),
                actual.getFailuresByIp()
        );

        assertEquals(
                expected.getFailuresByUsername(),
                actual.getFailuresByUsername()
        );

        assertEquals(
                expected.getSuspiciousIps(),
                actual.getSuspiciousIps()
        );

        assertEquals(
                expected.getSuspiciousUsernames(),
                actual.getSuspiciousUsernames()
        );

        assertEquals(
                expected.getAlerts().size(),
                actual.getAlerts().size()
        );
    }

    private void assertMatchesSequential(
            List<LogEntry> logs,
            int threads,
            MultithreadedAnalyzer.WorkerMode mode)
            throws InterruptedException {

        AnalysisResult expected =
                new SequentialAnalyzer().analyze(logs);

        AnalysisResult actual =
                new MultithreadedAnalyzer(
                        threads, mode
                ).analyze(logs);

        assertSameResults(expected, actual);
    }

    @Test
    void shouldMatchSequentialWithOneWorker()
            throws InterruptedException {

        assertMatchesSequential(
                createLogs(),
                1,
                MultithreadedAnalyzer.WorkerMode.RUNNABLE
        );
    }

    @Test
    void shouldMatchSequentialWithFourWorkers()
            throws InterruptedException {

        assertMatchesSequential(
                createLogs(),
                4,
                MultithreadedAnalyzer.WorkerMode.RUNNABLE
        );
    }

    @Test
    void shouldMatchSequentialUsingThreadMode()
            throws InterruptedException {

        assertMatchesSequential(
                createLogs(),
                4,
                MultithreadedAnalyzer.WorkerMode.THREAD
        );
    }

    @Test
    void shouldSupportMoreWorkersThanRecords()
            throws InterruptedException {

        List<LogEntry> logs = List.of(
                log(1, "192.168.1.10", "admin", "FAILED"),
                log(2, "192.168.1.20", "user", "SUCCESS")
        );

        MultithreadedAnalyzer analyzer =
                new MultithreadedAnalyzer(10);

        assertEquals(
                2,
                analyzer.analyzePartials(logs).size()
        );

        assertMatchesSequential(
                logs,
                10,
                MultithreadedAnalyzer.WorkerMode.RUNNABLE
        );
    }

    @Test
    void shouldHandleEmptyDataset()
            throws InterruptedException {

        assertMatchesSequential(
                List.of(),
                4,
                MultithreadedAnalyzer.WorkerMode.RUNNABLE
        );
    }

    @Test
    void shouldDetectFailuresAcrossPartitions()
            throws InterruptedException {

        List<LogEntry> logs = new ArrayList<>();

        for (int i = 0; i < 6; i++) {

            logs.add(log(
                    i,
                    "192.168.1.10",
                    "admin",
                    "FAILED"
            ));
        }

        var result = new MultithreadedAnalyzer(3)
                .analyze(logs);

        assertTrue(
                result.getSuspiciousIps()
                        .containsKey("192.168.1.10")
        );

        assertSameResults(
                new SequentialAnalyzer().analyze(logs),
                result
        );
    }

    @Test
    void shouldPreserveDistributedAttackDetection()
            throws InterruptedException {

        List<LogEntry> logs = new ArrayList<>();

        for (int i = 0; i < 10; i++) {

            logs.add(log(
                    i,
                    "192.168.1." + (i + 1),
                    "admin",
                    "FAILED"
            ));
        }

        assertMatchesSequential(
                logs,
                4,
                MultithreadedAnalyzer.WorkerMode.RUNNABLE
        );
    }

    @Test
    void shouldPreservePasswordSprayingDetection()
            throws InterruptedException {

        List<LogEntry> logs = new ArrayList<>();

        for (int i = 0; i < 10; i++) {

            logs.add(log(
                    i,
                    "192.168.1.10",
                    "user" + i,
                    "FAILED"
            ));
        }

        assertMatchesSequential(
                logs,
                4,
                MultithreadedAnalyzer.WorkerMode.THREAD
        );
    }

    @Test
    void shouldPreserveTimeWindowBoundaries()
            throws InterruptedException {

        List<LogEntry> logs = List.of(

                log(0, "192.168.1.10", "admin", "FAILED"),

                log(15, "192.168.1.10", "admin", "FAILED"),

                log(30, "192.168.1.10", "admin", "FAILED"),

                log(45, "192.168.1.10", "admin", "FAILED"),

                new LogEntry(
                        "2026-11-25 10:01:00",
                        "192.168.1.10",
                        "admin",
                        "FAILED"
                )
        );

        assertMatchesSequential(
                logs,
                3,
                MultithreadedAnalyzer.WorkerMode.RUNNABLE
        );
    }

    @Test
    void shouldSupportCustomThreshold()
            throws InterruptedException {

        List<LogEntry> logs = List.of(
                log(0, "192.168.1.10", "admin", "FAILED"),
                log(1, "192.168.1.10", "admin", "FAILED")
        );

        AnalysisResult expected =
                new SequentialAnalyzer().analyze(logs, 2);

        AnalysisResult actual =
                new MultithreadedAnalyzer(2)
                        .analyze(logs, 2);

        assertSameResults(expected, actual);
    }

    @Test
    void shouldRejectInvalidThreadCount() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new MultithreadedAnalyzer(0)
        );
    }

    @Test
    void shouldProduceConsistentRepeatedResults()
            throws InterruptedException {

        List<LogEntry> logs = createLogs();

        MultithreadedAnalyzer analyzer =
                new MultithreadedAnalyzer(4);

        AnalysisResult expected =
                new SequentialAnalyzer().analyze(logs);

        for (int i = 0; i < 20; i++) {

            assertSameResults(
                    expected,
                    analyzer.analyze(logs)
            );
        }
    }

    @Test
    void shouldMergeIndependentWorkerStatistics()
            throws InterruptedException {

        List<LogEntry> logs = createLogs();

        var result =
                new MultithreadedAnalyzer(4)
                        .analyzeStatistics(logs);

        var expected =
                new SequentialAnalyzer().analyze(logs);

        assertEquals(
                expected.getTotalLogs(),
                result.totalLogs()
        );

        assertEquals(
                expected.getSuccessfulLogins(),
                result.successfulLogins()
        );

        assertEquals(
                expected.getFailedLogins(),
                result.failedLogins()
        );

        assertEquals(
                expected.getFailuresByIp(),
                result.failuresByIp()
        );

        assertEquals(
                expected.getFailuresByUsername(),
                result.failuresByUsername()
        );
    }
}
