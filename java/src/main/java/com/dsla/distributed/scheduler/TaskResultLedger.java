package com.dsla.distributed.scheduler;

import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.TaskResponse;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Run-local, atomic, first-valid-result acceptance. No durable storage. */
public final class TaskResultLedger {
    private final List<DistributedTask> tasks;
    private final Map<UUID, DistributedTask> expected = new HashMap<>();
    private final Map<UUID, TaskResponse> accepted = new HashMap<>();
    private long duplicateResponses;

    public TaskResultLedger(List<DistributedTask> tasks, int expectedRecords) {
        this.tasks = List.copyOf(Objects.requireNonNull(tasks));
        TaskPartitioner.verifyCoverage(this.tasks, expectedRecords);
        for (DistributedTask task : this.tasks) {
            if (task.recordCount() < 1) {
                throw new IllegalArgumentException("Empty remote task");
            }
            expected.put(task.taskId(), task);
        }
    }

    /** Returns true for a new result, false for a consistent duplicate.
     * Invalid, failed or conflicting responses throw without changing accepted results. */
    public synchronized boolean accept(TaskResponse response, String expectedWorkerId) {
        Objects.requireNonNull(response);
        Objects.requireNonNull(expectedWorkerId);
        DistributedTask task = expected.get(response.taskId());
        if (task == null || !response.matchesTask(task)
                || !expectedWorkerId.equals(response.workerId())
                || !response.successful() || response.statistics() == null
                || response.statistics().totalLogs() != task.recordCount()) {
            throw new IllegalArgumentException("Unacceptable distributed response");
        }
        TaskResponse previous = accepted.get(task.taskId());
        if (previous != null) {
            if (!previous.statistics().equals(response.statistics())) {
                throw new IllegalStateException("Conflicting duplicate task result");
            }
            duplicateResponses++;
            return false;
        }
        accepted.put(task.taskId(), response);
        return true;
    }

    public synchronized int acceptedCount() { return accepted.size(); }
    public synchronized long duplicateResponses() { return duplicateResponses; }

    /** Return immutable results in original input range order, or fail explicitly. */
    public synchronized List<TaskResponse> finish() {
        if (accepted.size() != tasks.size()) {
            throw new IllegalStateException("Incomplete task results: "
                    + accepted.size() + "/" + tasks.size());
        }
        List<TaskResponse> ordered = new ArrayList<>(tasks.size());
        for (DistributedTask task : tasks) {
            ordered.add(accepted.get(task.taskId()));
        }
        return List.copyOf(ordered);
    }
}
