
package com.dsla.distributed;

import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.NetworkLogRecord;
import com.dsla.distributed.model.PartialStatistics;
import com.dsla.distributed.model.ProcessingMode;

import com.dsla.distributed.worker.WorkerAnalyzer;

import com.dsla.model.LogEntry;
import com.dsla.sequential.SequentialAnalyzer;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class WorkerAnalyzerTest {

    private NetworkLogRecord failed(
            String ip,
            String username) {

        return NetworkLogRecord.of(
                "2026-12-07 10:00:00",
                ip,
                username,
                "FAILED"
        );
    }

    private NetworkLogRecord successful() {

        return NetworkLogRecord.of(
                "2026-12-07 10:00:01",
                "192.168.1.20",
                "user",
                "SUCCESS"
        );
    }

    private List<NetworkLogRecord> mixedRecords() {

        return List.of(
                failed(
                        "192.168.1.10",
                        "admin"
                ),

                successful(),

                failed(
                        "192.168.1.10",
                        "admin"
                ),

                NetworkLogRecord.absent(),

                NetworkLogRecord.of(
                        "invalid-date",
                        "192.168.1.30",
                        "root",
                        "FAILED"
                ),

                NetworkLogRecord.of(
                        "2026-12-07 10:00:02",
                        "192.168.1.30",
                        "root",
                        "UNKNOWN"
                )
        );
    }

    private DistributedTask task(
            ProcessingMode mode,
            int parallelism,
            int threshold,
            int failureThreshold,
            List<NetworkLogRecord> records) {

        return new DistributedTask(
                UUID.randomUUID(),
                0,
                mode,
                parallelism,
                threshold,
                failureThreshold,
                records
        );
    }

    private PartialStatistics expected(
            List<NetworkLogRecord> records) {

        List<LogEntry> logs =
                new ArrayList<>();

        for (var record : records) {

            logs.add(record.toLogEntry());
        }

        return PartialStatistics.fromAnalysisResult(
                new SequentialAnalyzer(5)
                        .analyze(logs, 0)
        );
    }

    @Test
    void sequentialModeProducesCorrectCounts()
            throws Exception {

        var result = new WorkerAnalyzer().analyze(
                task(
                        ProcessingMode.SEQUENTIAL,
                        1, 16, 5,
                        mixedRecords()
                )
        );

        assertEquals(6, result.totalLogs());

        assertEquals(1, result.successfulLogins());

        assertEquals(2, result.failedLogins());

        assertEquals(3, result.invalidLogs());
    }

    @Test
    void multithreadedModeMatchesSequential()
            throws Exception {

        var records = mixedRecords();

        var result = new WorkerAnalyzer().analyze(
                task(
                        ProcessingMode.MULTITHREADED,
                        4, 16, 5,
                        records
                )
        );

        assertEquals(
                expected(records),
                result
        );
    }

    @Test
    void forkJoinModeMatchesSequential()
            throws Exception {

        var records = mixedRecords();

        var result = new WorkerAnalyzer().analyze(
                task(
                        ProcessingMode.FORK_JOIN,
                        4, 1, 5,
                        records
                )
        );

        assertEquals(
                expected(records),
                result
        );
    }

    @Test
    void preservesFailureMaps()
            throws Exception {

        var result = new WorkerAnalyzer().analyze(
                task(
                        ProcessingMode.SEQUENTIAL,
                        1, 16, 5,
                        mixedRecords()
                )
        );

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
    void allModesHandleOnlyInvalidRecords()
            throws Exception {

        var records = List.of(
                NetworkLogRecord.absent(),

                NetworkLogRecord.of(
                        null,
                        null,
                        null,
                        null
                ),

                NetworkLogRecord.of(
                        "bad-date",
                        "ip",
                        "user",
                        "FAILED"
                )
        );

        var analyzer = new WorkerAnalyzer();

        for (ProcessingMode mode
                : ProcessingMode.values()) {

            var result = analyzer.analyze(
                    task(
                            mode,
                            2, 1, 5,
                            records
                    )
            );

            assertEquals(3, result.totalLogs());

            assertEquals(3, result.invalidLogs());

            assertEquals(0, result.validLogs());
        }
    }

    @Test
    void allModesHandleOnlySuccessfulRecords()
            throws Exception {

        var records =
                Collections.nCopies(
                        10,
                        successful()
                );

        var analyzer = new WorkerAnalyzer();

        for (ProcessingMode mode
                : ProcessingMode.values()) {

            var result = analyzer.analyze(
                    task(
                            mode,
                            2, 2, 5,
                            records
                    )
            );

            assertEquals(
                    10,
                    result.successfulLogins()
            );

            assertEquals(
                    0,
                    result.failedLogins()
            );

            assertTrue(
                    result.failuresByIp()
                          .isEmpty()
            );
        }
    }

    @Test
    void allModesHandleOnlyFailedRecords()
            throws Exception {

        var records =
                Collections.nCopies(
                        10,
                        failed(
                                "192.168.1.10",
                                "admin"
                        )
                );

        var analyzer = new WorkerAnalyzer();

        for (ProcessingMode mode
                : ProcessingMode.values()) {

            var result = analyzer.analyze(
                    task(
                            mode,
                            2, 2, 5,
                            records
                    )
            );

            assertEquals(
                    10,
                    result.failedLogins()
            );

            assertEquals(
                    Map.of("admin", 10),
                    result.failuresByUsername()
            );
        }
    }

    @Test
    void preservesStrictFieldValidation()
            throws Exception {

        var records = List.of(

                NetworkLogRecord.of(
                        "2026-12-07 10:00:00",
                        null,
                        "admin",
                        "FAILED"
                ),

                NetworkLogRecord.of(
                        "2026-12-07 10:00:00",
                        "ip",
                        " ",
                        "FAILED"
                ),

                NetworkLogRecord.of(
                        "2026-02-30 10:00:00",
                        "ip",
                        "admin",
                        "FAILED"
                ),

                NetworkLogRecord.of(
                        "2026-12-07 10:00:00",
                        "ip",
                        "admin",
                        null
                ),

                NetworkLogRecord.of(
                        "2026-12-07 10:00:00",
                        "ip",
                        "admin",
                        "failed"
                )
        );

        var analyzer = new WorkerAnalyzer();

        for (ProcessingMode mode
                : ProcessingMode.values()) {

            var result = analyzer.analyze(
                    task(
                            mode,
                            2, 1, 5,
                            records
                    )
            );

            assertEquals(
                    expected(records),
                    result
            );
        }
    }

    @Test
    void supportsMaximumPartitionSize()
            throws Exception {

        var records =
                Collections.nCopies(
                        4096,
                        successful()
                );

        var result =
                new WorkerAnalyzer().analyze(
                        task(
                                ProcessingMode.FORK_JOIN,
                                4, 128, 5,
                                records
                        )
                );

        assertEquals(
                4096,
                result.totalLogs()
        );

        assertEquals(
                4096,
                result.successfulLogins()
        );
    }

    @Test
    void differentParallelismPreservesResults()
            throws Exception {

        var records = mixedRecords();

        var analyzer = new WorkerAnalyzer();

        for (int p : new int[]{1, 2, 4, 8}) {

            assertEquals(
                    expected(records),

                    analyzer.analyze(
                            task(
                                    ProcessingMode.MULTITHREADED,
                                    p, 2, 5,
                                    records
                            )
                    )
            );
        }
    }

    @Test
    void differentForkJoinThresholdsPreserveResults()
            throws Exception {

        var records = mixedRecords();

        var analyzer = new WorkerAnalyzer();

        for (int threshold :
                new int[]{1, 2, 4, 16}) {

            assertEquals(
                    expected(records),

                    analyzer.analyze(
                            task(
                                    ProcessingMode.FORK_JOIN,
                                    4, threshold, 5,
                                    records
                            )
                    )
            );
        }
    }

    @Test
    void customSecurityThresholdPreservesStatistics()
            throws Exception {

        var records = mixedRecords();

        var analyzer = new WorkerAnalyzer();

        for (int threshold :
                new int[]{1, 3, 5, 10}) {

            assertEquals(
                    expected(records),

                    analyzer.analyze(
                            task(
                                    ProcessingMode.SEQUENTIAL,
                                    1, 16, threshold,
                                    records
                            )
                    )
            );
        }
    }

    @Test
    void rejectsRequestedParallelismAboveLocalLimit() {

        var analyzer =
                new WorkerAnalyzer(2);

        assertThrows(
                IllegalArgumentException.class,

                () -> analyzer.analyze(
                        task(
                                ProcessingMode.FORK_JOIN,
                                4, 16, 5,
                                mixedRecords()
                        )
                )
        );
    }

    @Test
    void rejectsInvalidLocalParallelismLimit() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new WorkerAnalyzer(0)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new WorkerAnalyzer(33)
        );
    }

    @Test
    void repeatedAnalysisDoesNotAccumulateResults()
            throws Exception {

        var analyzer =
                new WorkerAnalyzer();

        var task = task(
                ProcessingMode.FORK_JOIN,
                4, 2, 5,
                mixedRecords()
        );

        var first = analyzer.analyze(task);

        for (int i = 0; i < 5; i++) {

            assertEquals(
                    first,
                    analyzer.analyze(task)
            );
        }
    }

    @Test
    void preservesPreexistingThreadInterruption() {

        var analyzer =
                new WorkerAnalyzer();

        var task = task(
                ProcessingMode.SEQUENTIAL,
                1, 16, 5,
                mixedRecords()
        );

        Thread.currentThread().interrupt();

        try {

            assertThrows(
                    InterruptedException.class,
                    () -> analyzer.analyze(task)
            );

            assertTrue(
                    Thread.currentThread()
                          .isInterrupted()
            );

        } finally {

            Thread.interrupted();
        }
    }
}
