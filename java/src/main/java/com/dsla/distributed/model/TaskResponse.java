
package com.dsla.distributed.model;

import com.dsla.distributed.protocol.ProtocolConstants;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

public record TaskResponse(
        UUID taskId,
        int startIndex,
        int recordCount,
        String workerId,
        ProcessingMode mode,
        boolean successful,
        PartialStatistics statistics,
        String errorMessage,
        long processingNanos) {

    public TaskResponse {

        Objects.requireNonNull(taskId);

        Objects.requireNonNull(mode);

        validateText(
                workerId,
                "Worker identifier"
        );

        if (startIndex < 0
                || recordCount < 1
                || recordCount
                   > ProtocolConstants.MAX_RECORDS_PER_TASK) {

            throw new IllegalArgumentException(
                    "Invalid response record range"
            );
        }

        Math.addExact(
                startIndex,
                recordCount
        );

        if (processingNanos < 0) {

            throw new IllegalArgumentException(
                    "Processing duration cannot be negative"
            );
        }

        if (successful) {

            Objects.requireNonNull(
                    statistics,
                    "Successful response requires statistics"
            );

            if (errorMessage != null) {

                throw new IllegalArgumentException(
                        "Successful response cannot contain an error"
                );
            }

            if (statistics.totalLogs()
                    != recordCount) {

                throw new IllegalArgumentException(
                        "Statistics do not cover assigned records"
                );
            }

        } else {

            if (statistics != null) {

                throw new IllegalArgumentException(
                        "Failed response cannot contain statistics"
                );
            }

            validateText(
                    errorMessage,
                    "Error message"
            );
        }
    }

    private static void validateText(
            String value,
            String field) {

        if (value == null || value.isBlank()) {

            throw new IllegalArgumentException(
                    field + " cannot be blank"
            );
        }

        if (value.getBytes(
                StandardCharsets.UTF_8
            ).length
                > ProtocolConstants.MAX_STRING_BYTES) {

            throw new IllegalArgumentException(
                    field + " exceeds byte limit"
            );
        }
    }

    public static TaskResponse success(
            DistributedTask task,
            String workerId,
            PartialStatistics statistics,
            long processingNanos) {

        return new TaskResponse(
                task.taskId(),
                task.startIndex(),
                task.recordCount(),
                workerId,
                task.mode(),
                true,
                statistics,
                null,
                processingNanos
        );
    }

    public static TaskResponse failure(
            DistributedTask task,
            String workerId,
            String errorMessage,
            long processingNanos) {

        return new TaskResponse(
                task.taskId(),
                task.startIndex(),
                task.recordCount(),
                workerId,
                task.mode(),
                false,
                null,
                errorMessage,
                processingNanos
        );
    }

    public int endExclusive() {

        return Math.addExact(
                startIndex,
                recordCount
        );
    }

    public double processingMilliseconds() {

        return processingNanos / 1_000_000.0;
    }

    public boolean matchesTask(
            DistributedTask task) {

        Objects.requireNonNull(task);

        return taskId.equals(task.taskId())

                && startIndex
                   == task.startIndex()

                && recordCount
                   == task.recordCount()

                && mode == task.mode();
    }
}
