package com.dsla.distributed.model;

import com.dsla.distributed.protocol.ProtocolConstants;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record DistributedTask(
        UUID taskId,
        int startIndex,
        ProcessingMode mode,
        int parallelism,
        int taskThreshold,
        int failureThreshold,
        List<NetworkLogRecord> records) {

    public DistributedTask {

        Objects.requireNonNull(taskId);

        Objects.requireNonNull(mode);

        records = List.copyOf(records);

        if (startIndex < 0) {

            throw new IllegalArgumentException(
                    "Start index cannot be negative"
            );
        }

        if (records.isEmpty()
                || records.size()
                   > ProtocolConstants.MAX_RECORDS_PER_TASK) {

            throw new IllegalArgumentException(
                    "Invalid distributed partition size"
            );
        }

        Math.addExact(startIndex, records.size());

        if (parallelism < 1
                || parallelism
                   > ProtocolConstants.MAX_PARALLELISM) {

            throw new IllegalArgumentException(
                    "Invalid worker parallelism"
            );
        }

        if (taskThreshold < 1) {

            throw new IllegalArgumentException(
                    "Task threshold must be positive"
            );
        }

        if (failureThreshold < 1) {

            throw new IllegalArgumentException(
                    "Failure threshold must be positive"
            );
        }
    }

    public int recordCount() {

        return records.size();
    }

    public int endExclusive() {

        return Math.addExact(
                startIndex,
                records.size()
        );
    }
}