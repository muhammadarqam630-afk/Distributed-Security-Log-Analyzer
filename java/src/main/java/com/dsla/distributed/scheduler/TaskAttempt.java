package com.dsla.distributed.scheduler;

import java.util.Objects;
import java.util.UUID;

/** A completed exchange attempt, excluding time waiting for a worker permit. */
public record TaskAttempt(UUID taskId, int taskIndex, int attemptNumber,
                          String workerId, Outcome outcome, long elapsedNanos) {
    public enum Outcome { SUCCESS, TIMEOUT, TLS_REJECTED, PROTOCOL_ERROR, IO_ERROR, REMOTE_FAILURE }

    public TaskAttempt {
        Objects.requireNonNull(taskId);
        Objects.requireNonNull(outcome);
        if (taskIndex < 0 || attemptNumber < 1 || workerId == null
                || workerId.isBlank() || elapsedNanos < 0) {
            throw new IllegalArgumentException("Invalid attempt telemetry");
        }
    }

    public double elapsedMilliseconds() {
        return elapsedNanos / 1_000_000.0;
    }
}
