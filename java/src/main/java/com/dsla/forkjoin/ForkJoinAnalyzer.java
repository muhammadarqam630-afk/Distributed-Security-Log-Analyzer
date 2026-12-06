
package com.dsla.forkjoin;

import com.dsla.model.LogEntry;
import com.dsla.model.AnalysisResult;
import com.dsla.sequential.SequentialAnalyzer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import java.util.concurrent.atomic.AtomicBoolean;

public final class ForkJoinAnalyzer {

    private final ForkJoinConfiguration configuration;

    public ForkJoinAnalyzer(
            ForkJoinConfiguration configuration) {

        this.configuration =
                Objects.requireNonNull(configuration);
    }

    public ForkJoinAnalyzer(
            int parallelism,
            int threshold) {

        this(new ForkJoinConfiguration(
                parallelism,
                threshold
        ));
    }

    public ForkJoinAnalyzer(
            int parallelism,
            int threshold,
            int failureThreshold) {

        this(new ForkJoinConfiguration(
                parallelism,
                threshold,
                failureThreshold
        ));
    }

    public ForkJoinConfiguration getConfiguration() {

        return configuration;
    }

    public ForkJoinExecutionResult execute(
            List<LogEntry> logs)
            throws InterruptedException {

        return execute(logs, 0);
    }

    public ForkJoinExecutionResult execute(
            List<LogEntry> logs,
            int readerInvalidRecords)
            throws InterruptedException {

        if (readerInvalidRecords < 0) {

            throw new IllegalArgumentException(
                    "Invalid reader record count"
            );
        }

        checkInterruption();

        long start = System.nanoTime();

        List<LogEntry> snapshot =
                Collections.unmodifiableList(
                        new ArrayList<>(
                                Objects.requireNonNull(logs)
                        )
                );

        var statistics =
                new ForkJoinTaskStatistics();

        var cancelled =
                new AtomicBoolean(false);

        var task =
                new LogAnalysisTask(
                        snapshot,
                        0,
                        snapshot.size(),
                        configuration.taskThreshold(),
                        0,
                        statistics,
                        cancelled
                );

        var manager =
                new ForkJoinPoolManager(
                        configuration.parallelism()
                );

        var execution =
                manager.execute(task, cancelled);

        ForkJoinPartialResult partial =
                execution.result();

        var taskSnapshot =
                statistics.snapshot();

        if (partial.totalLogs() != snapshot.size()
                || !taskSnapshot.isConsistent()
                || taskSnapshot.processedRecords()
                   != snapshot.size()) {

            throw new IllegalStateException(
                    "Recursive analysis statistics mismatch"
            );
        }

        checkInterruption();

        long detectionStart =
                System.nanoTime();

        AnalysisResult security =
                new SequentialAnalyzer(
                        configuration.failureThreshold()
                ).analyze(
                        snapshot,
                        readerInvalidRecords
                );

        long detectionTime =
                System.nanoTime() - detectionStart;

        verifyStatistics(
                partial,
                security,
                readerInvalidRecords
        );

        checkInterruption();

        return new ForkJoinExecutionResult(
                configuration,
                partial,
                taskSnapshot,
                execution,
                security,
                readerInvalidRecords,
                detectionTime,
                System.nanoTime() - start
        );
    }

    public AnalysisResult analyze(
            List<LogEntry> logs)
            throws InterruptedException {

        return execute(logs)
                .securityResult();
    }

    public AnalysisResult analyze(
            List<LogEntry> logs,
            int readerInvalidRecords)
            throws InterruptedException {

        return execute(
                logs,
                readerInvalidRecords
        ).securityResult();
    }

    public record ClassificationResult(
            int[] classifications,
            ForkJoinTaskStatistics.Snapshot taskStatistics,
            ForkJoinPoolManager.Execution<Void> poolExecution) {

        public ClassificationResult {

            classifications =
                    classifications.clone();

            Objects.requireNonNull(taskStatistics);

            Objects.requireNonNull(poolExecution);
        }

        @Override
        public int[] classifications() {

            return classifications.clone();
        }
    }

    public ClassificationResult classifyWithStatistics(
            List<LogEntry> logs)
            throws InterruptedException {

        checkInterruption();

        List<LogEntry> snapshot =
                Collections.unmodifiableList(
                        new ArrayList<>(
                                Objects.requireNonNull(logs)
                        )
                );

        int[] output =
                new int[snapshot.size()];

        var statistics =
                new ForkJoinTaskStatistics();

        var cancelled =
                new AtomicBoolean(false);

        var task =
                new LogClassificationAction(
                        snapshot,
                        output,
                        0,
                        snapshot.size(),
                        configuration.taskThreshold(),
                        0,
                        statistics,
                        cancelled
                );

        var manager =
                new ForkJoinPoolManager(
                        configuration.parallelism()
                );

        var execution =
                manager.execute(task, cancelled);

        var taskSnapshot =
                statistics.snapshot();

        if (!taskSnapshot.isConsistent()
                || taskSnapshot.processedRecords()
                   != snapshot.size()
                || !execution.poolTerminated()) {

            throw new IllegalStateException(
                    "Classification execution mismatch"
            );
        }

        return new ClassificationResult(
                output,
                taskSnapshot,
                execution
        );
    }

    public int[] classify(
            List<LogEntry> logs)
            throws InterruptedException {

        return classifyWithStatistics(logs)
                .classifications();
    }

    private static void verifyStatistics(
            ForkJoinPartialResult partial,
            AnalysisResult security,
            int readerInvalidRecords) {

        int expectedInvalid = Math.addExact(
                partial.invalidLogs(),
                readerInvalidRecords
        );

        int expectedTotal = Math.addExact(
                partial.totalLogs(),
                readerInvalidRecords
        );

        if (security.getTotalLogs() != expectedTotal

                || security.getSuccessfulLogins()
                   != partial.successfulLogins()

                || security.getFailedLogins()
                   != partial.failedLogins()

                || security.getInvalidLogs()
                   != expectedInvalid

                || !security.getFailuresByIp().equals(
                        partial.failuresByIp()
                )

                || !security.getFailuresByUsername().equals(
                        partial.failuresByUsername()
                )) {

            throw new IllegalStateException(
                    "ForkJoin and sequential statistics differ"
            );
        }
    }

    private static void checkInterruption()
            throws InterruptedException {

        if (Thread.currentThread().isInterrupted()) {

            throw new InterruptedException(
                    "ForkJoin analysis interrupted"
            );
        }
    }
}
