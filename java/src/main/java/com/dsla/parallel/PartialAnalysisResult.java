
package com.dsla.parallel;

import com.dsla.model.LogEntry;
import com.dsla.detection.GlobalThreatAnalysis;

import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Objects;

public final class PartialAnalysisResult {

    private final int partitionId;

    private final List<LogEntry> records;

    private final int successfulLogins;
    private final int failedLogins;
    private final int otherRecords;

    private final Map<String, Integer> failuresByIp;
    private final Map<String, Integer> failuresByUsername;

    private PartialAnalysisResult(
            int partitionId,
            List<LogEntry> records,
            int successfulLogins,
            int failedLogins,
            int otherRecords,
            Map<String, Integer> failuresByIp,
            Map<String, Integer> failuresByUsername) {

        this.partitionId = partitionId;
        this.records = List.copyOf(records);

        this.successfulLogins = successfulLogins;
        this.failedLogins = failedLogins;
        this.otherRecords = otherRecords;

        this.failuresByIp = Map.copyOf(failuresByIp);

        this.failuresByUsername =
                Map.copyOf(failuresByUsername);
    }

    public static PartialAnalysisResult analyze(
            int partitionId,
            List<LogEntry> records) {

        return analyze(partitionId, records, false);
    }

    static PartialAnalysisResult analyze(int partitionId, List<LogEntry> records, boolean validateFields) {

        if (partitionId < 0) {
            throw new IllegalArgumentException(
                    "Partition ID cannot be negative"
            );
        }

        Objects.requireNonNull(records);

        List<LogEntry> snapshot =
                List.copyOf(records);

        int successful = 0;
        int failed = 0;
        int other = 0;

        Map<String, Integer> byIp =
                new HashMap<>();

        Map<String, Integer> byUsername =
                new HashMap<>();

        for (LogEntry log : snapshot) {

            if (Thread.currentThread().isInterrupted()) {
                throw new java.util.concurrent
                        .CancellationException(
                        "Worker interrupted"
                );
            }

            if (validateFields && !GlobalThreatAnalysis.hasValidFields(log)) {

                other++;

            } else if (log.isSuccessfulLogin()) {

                successful++;

            } else if (log.isFailedLogin()) {

                failed++;

                byIp.merge(
                        log.getIpAddress(),
                        1,
                        Integer::sum
                );

                byUsername.merge(
                        log.getUsername(),
                        1,
                        Integer::sum
                );

            } else {

                other++;
            }
        }

        return new PartialAnalysisResult(
                partitionId,
                snapshot,
                successful,
                failed,
                other,
                byIp,
                byUsername
        );
    }

    public int getPartitionId() {
        return partitionId;
    }

    public int getTotalLogs() {
        return records.size();
    }

    public int getSuccessfulLogins() {
        return successfulLogins;
    }

    public int getFailedLogins() {
        return failedLogins;
    }

    public int getOtherRecords() {
        return otherRecords;
    }

    public Map<String, Integer> getFailuresByIp() {
        return failuresByIp;
    }

    public Map<String, Integer> getFailuresByUsername() {
        return failuresByUsername;
    }

    public List<LogEntry> getRecords() {
        return records;
    }
}
