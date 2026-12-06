
package com.dsla.forkjoin;

import com.dsla.model.AnalysisResult;

import java.util.Objects;

public record ForkJoinExecutionResult(
        ForkJoinConfiguration configuration,
        ForkJoinPartialResult partialResult,
        ForkJoinTaskStatistics.Snapshot taskStatistics,
        ForkJoinPoolManager.Execution<ForkJoinPartialResult>
                poolExecution,
        AnalysisResult securityResult,
        int readerInvalidRecords,
        long globalDetectionNanos,
        long totalExecutionNanos) {

    public ForkJoinExecutionResult {

        Objects.requireNonNull(configuration);
        Objects.requireNonNull(partialResult);
        Objects.requireNonNull(taskStatistics);
        Objects.requireNonNull(poolExecution);
        Objects.requireNonNull(securityResult);

        if (readerInvalidRecords < 0
                || globalDetectionNanos < 0
                || totalExecutionNanos < 0) {

            throw new IllegalArgumentException(
                    "Invalid execution measurements"
            );
        }

        if (!taskStatistics.isConsistent()) {

            throw new IllegalArgumentException(
                    "Inconsistent task statistics"
            );
        }

        if (partialResult.totalLogs()
                != taskStatistics.processedRecords()) {

            throw new IllegalArgumentException(
                    "Processed record count mismatch"
            );
        }

        if (!poolExecution.poolTerminated()) {

            throw new IllegalArgumentException(
                    "Pool did not terminate"
            );
        }
    }

    public long estimatedStealCount() {

        return poolExecution
                .finalSnapshot()
                .estimatedSteals();
    }

    public int participatingWorkers() {

        return taskStatistics
                .participatingWorkers();
    }

    public double recursiveExecutionMilliseconds() {

        return poolExecution
                .elapsedMilliseconds();
    }

    public double globalDetectionMilliseconds() {

        return globalDetectionNanos / 1_000_000.0;
    }

    public double totalExecutionMilliseconds() {

        return totalExecutionNanos / 1_000_000.0;
    }

    public boolean poolTerminated() {

        return poolExecution.poolTerminated();
    }

    public int totalInvalidRecords() {

        return Math.addExact(
                readerInvalidRecords,
                partialResult.invalidLogs()
        );
    }
}
