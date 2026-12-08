package com.dsla.distributed.scheduler;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Explicit exhaustion; never represents a successful partial schedule. */
public final class TaskExecutionException extends IOException {
    private static final long serialVersionUID = 1L;
    private final UUID taskId;
    private final List<TaskAttempt> attempts;

    public TaskExecutionException(UUID taskId, List<TaskAttempt> attempts, Throwable cause) {
        super("Task " + Objects.requireNonNull(taskId) + " exhausted "
                + attempts.size() + " attempt(s)", cause);
        this.taskId = taskId;
        this.attempts = List.copyOf(attempts);
    }

    public UUID taskId() { return taskId; }
    public List<TaskAttempt> attempts() { return attempts; }
}
