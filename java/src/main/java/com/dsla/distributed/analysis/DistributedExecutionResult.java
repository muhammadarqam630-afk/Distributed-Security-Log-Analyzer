package com.dsla.distributed.analysis;

import com.dsla.distributed.model.PartialStatistics;
import com.dsla.distributed.scheduler.ScheduleResult;
import com.dsla.model.AnalysisResult;
import java.util.Objects;

/** Successful analysis and run-local telemetry. AnalysisResult itself is mutable. */
public record DistributedExecutionResult(DistributedConfiguration configuration,
        AnalysisResult securityResult, PartialStatistics mergedStatistics, ScheduleResult schedule,
        int readerInvalidRecords, long partitionNanos, long mergeNanos,
        long globalDetectionNanos, long totalExecutionNanos) {
    public DistributedExecutionResult {
        Objects.requireNonNull(configuration);
        Objects.requireNonNull(securityResult);
        Objects.requireNonNull(mergedStatistics);
        Objects.requireNonNull(schedule);
        if (readerInvalidRecords < 0 || partitionNanos < 0 || mergeNanos < 0
                || globalDetectionNanos < 0 || totalExecutionNanos < 0) {
            throw new IllegalArgumentException("Invalid execution telemetry");
        }
        if (securityResult.getTotalLogs() != Math.addExact(mergedStatistics.totalLogs(), readerInvalidRecords)
                || securityResult.getInvalidLogs() != Math.addExact(mergedStatistics.invalidLogs(), readerInvalidRecords)
                || securityResult.getSuccessfulLogins() != mergedStatistics.successfulLogins()
                || securityResult.getFailedLogins() != mergedStatistics.failedLogins()
                || !securityResult.getFailuresByIp().equals(mergedStatistics.failuresByIp())
                || !securityResult.getFailuresByUsername().equals(mergedStatistics.failuresByUsername())) {
            throw new IllegalArgumentException("Execution result accounting mismatch");
        }
    }
    public int inputRecords() { return mergedStatistics.totalLogs(); }
    public int taskCount() { return schedule.responses().size(); }
    public double partitionMilliseconds() { return partitionNanos / 1_000_000.0; }
    public double schedulingMilliseconds() { return schedule.elapsedMilliseconds(); }
    public double mergeMilliseconds() { return mergeNanos / 1_000_000.0; }
    public double globalDetectionMilliseconds() { return globalDetectionNanos / 1_000_000.0; }
    public double aggregationMilliseconds() { return mergeMilliseconds() + globalDetectionMilliseconds(); }
    public double totalExecutionMilliseconds() { return totalExecutionNanos / 1_000_000.0; }
}
