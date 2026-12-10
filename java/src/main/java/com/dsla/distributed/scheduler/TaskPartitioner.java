
package com.dsla.distributed.scheduler;

import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.NetworkLogRecord;
import com.dsla.distributed.model.ProcessingMode;

import com.dsla.distributed.protocol.ProtocolConstants;
import com.dsla.model.LogEntry;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class TaskPartitioner {

    private TaskPartitioner() {
    }

    public static List<DistributedTask> partition(
            List<LogEntry> logs,
            int partitionSize,
            ProcessingMode mode,
            int parallelism,
            int taskThreshold,
            int failureThreshold) {
        return partition(logs, partitionSize, mode, parallelism, taskThreshold, failureThreshold, null);
    }

    public static List<DistributedTask> partitionForJob(List<LogEntry> logs, int partitionSize, ProcessingMode mode,
                                                       int parallelism, int taskThreshold, int failureThreshold,
                                                       UUID jobId) {
        return partition(logs, partitionSize, mode, parallelism, taskThreshold, failureThreshold,
                Objects.requireNonNull(jobId, "Job identifier"));
    }

    private static List<DistributedTask> partition(List<LogEntry> logs, int partitionSize, ProcessingMode mode,
                                                   int parallelism, int taskThreshold, int failureThreshold,
                                                   UUID jobId) {
        Objects.requireNonNull(logs);

        validateConfiguration(
                partitionSize,
                mode,
                parallelism,
                taskThreshold,
                failureThreshold
        );

        // Copy the list structure before partitioning.
        // ArrayList preserves null log entries.
        List<LogEntry> snapshot =
                new ArrayList<>(logs);

        List<DistributedTask> tasks =
                new ArrayList<>();

        Set<UUID> identifiers =
                new HashSet<>();

        for (int start = 0;
             start < snapshot.size();) {

            int count = Math.min(
                    partitionSize,
                    snapshot.size() - start
            );

            int end = start + count;

            List<NetworkLogRecord> records =
                    new ArrayList<>(count);

            for (int i = start; i < end; i++) {

                records.add(
                        NetworkLogRecord.fromLogEntry(
                                snapshot.get(i)
                        )
                );
            }

            UUID id;
            if (jobId == null) {
                do {
                    id = UUID.randomUUID();
                } while (!identifiers.add(id));
            } else {
                byte[] name = ByteBuffer.allocate(2 * Long.BYTES + Integer.BYTES)
                        .putLong(jobId.getMostSignificantBits()).putLong(jobId.getLeastSignificantBits())
                        .putInt(start).array();
                id = UUID.nameUUIDFromBytes(name);
                if (!identifiers.add(id)) {
                    throw new IllegalStateException("Duplicate checkpoint task identifier");
                }
            }

            tasks.add(
                    new DistributedTask(
                            id,
                            start,
                            mode,
                            parallelism,
                            taskThreshold,
                            failureThreshold,
                            records
                    )
            );

            start = end;
        }

        verifyCoverage(
                tasks,
                snapshot.size()
        );

        return List.copyOf(tasks);
    }

    public static void verifyCoverage(
            List<DistributedTask> tasks,
            int expectedRecords) {

        Objects.requireNonNull(tasks);

        if (expectedRecords < 0) {

            throw new IllegalArgumentException(
                    "Expected record count cannot be negative"
            );
        }

        int expectedStart = 0;

        Set<UUID> identifiers =
                new HashSet<>();

        for (DistributedTask task : tasks) {

            Objects.requireNonNull(task);

            if (!identifiers.add(
                    task.taskId()
            )) {

                throw new IllegalArgumentException(
                        "Duplicate distributed task identifier"
                );
            }

            if (task.startIndex()
                    != expectedStart) {

                throw new IllegalArgumentException(
                        "Missing, overlapping or unordered task range"
                );
            }

            expectedStart =
                    task.endExclusive();

            if (expectedStart
                    > expectedRecords) {

                throw new IllegalArgumentException(
                        "Task coverage exceeds expected records"
                );
            }
        }

        if (expectedStart
                != expectedRecords) {

            throw new IllegalArgumentException(
                    "Incomplete distributed task coverage"
            );
        }
    }

    private static void validateConfiguration(
            int partitionSize,
            ProcessingMode mode,
            int parallelism,
            int taskThreshold,
            int failureThreshold) {

        Objects.requireNonNull(mode);

        if (partitionSize < 1
                || partitionSize
                   > ProtocolConstants
                        .MAX_RECORDS_PER_TASK) {

            throw new IllegalArgumentException(
                    "Invalid distributed partition size"
            );
        }

        if (parallelism < 1
                || parallelism
                   > ProtocolConstants
                        .MAX_PARALLELISM) {

            throw new IllegalArgumentException(
                    "Invalid worker parallelism"
            );
        }

        if (taskThreshold < 1
                || failureThreshold < 1) {

            throw new IllegalArgumentException(
                    "Task and failure thresholds must be positive"
            );
        }
    }
}
