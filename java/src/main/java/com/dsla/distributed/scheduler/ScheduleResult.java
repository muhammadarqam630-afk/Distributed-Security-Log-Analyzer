package com.dsla.distributed.scheduler;

import com.dsla.distributed.model.TaskResponse;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** A successful schedule only; responses are ordered by original task range. */
public record ScheduleResult(List<TaskResponse> responses, List<TaskAttempt> attempts,
                             int peakConcurrentExchanges, long duplicateResponses,
                             long elapsedNanos) {
    public ScheduleResult {
        responses = List.copyOf(responses);
        attempts = List.copyOf(attempts);
        if (peakConcurrentExchanges < 0 || duplicateResponses < 0 || elapsedNanos < 0) {
            throw new IllegalArgumentException("Invalid schedule telemetry");
        }
    }

    public long retryAttempts() {
        return attempts.stream().filter(a -> a.attemptNumber() > 1).count();
    }

    public long failedAttempts() {
        return attempts.stream().filter(a -> a.outcome() != TaskAttempt.Outcome.SUCCESS).count();
    }

    /** Attempts are stored in task-index and attempt-number order. */
    public long reassignments() {
        Map<UUID, String> previous = new HashMap<>();
        long changes = 0;
        for (TaskAttempt attempt : attempts) {
            String old = previous.put(attempt.taskId(), attempt.workerId());
            if (old != null && !old.equals(attempt.workerId())) changes++;
        }
        return changes;
    }

    public Set<String> successfulWorkers() {
        Set<String> workers = new HashSet<>();
        for (TaskResponse response : responses) workers.add(response.workerId());
        return Set.copyOf(workers);
    }

    public double elapsedMilliseconds() { return elapsedNanos / 1_000_000.0; }
}
