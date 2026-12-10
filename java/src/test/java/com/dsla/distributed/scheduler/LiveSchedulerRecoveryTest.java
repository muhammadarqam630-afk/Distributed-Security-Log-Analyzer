package com.dsla.distributed.scheduler;

import com.dsla.distributed.analysis.DistributedResultAggregator;
import com.dsla.distributed.coordinator.WorkerHealthRegistry;
import com.dsla.distributed.model.ProcessingMode;
import com.dsla.distributed.model.TaskResponse;
import com.dsla.distributed.model.WorkerEndpoint;
import com.dsla.distributed.worker.WorkerAnalyzer;
import com.dsla.model.LogEntry;
import com.dsla.mpi.MpiSecurity;
import com.dsla.sequential.SequentialAnalyzer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LiveSchedulerRecoveryTest {
    @TempDir
    Path directory;

    private static final WorkerEndpoint PRIMARY = WorkerEndpoint.parse("primary@127.0.0.1:5001");
    private static final WorkerEndpoint REPLACEMENT = WorkerEndpoint.parse("replacement@127.0.0.1:5002");
    private static final Duration WAIT = Duration.ofSeconds(1);

    @Test
    void reassignsFailedWorkToAWorkerRegisteredDuringTheRun() throws Exception {
        var workers = workers();
        var task = tasks(UUID.randomUUID()).get(0);
        var scheduler = new DistributedScheduler(workers, (worker, assigned) -> {
            if (worker.equals(PRIMARY)) {
                workers.register(REPLACEMENT);
                throw new IOException("Injected worker outage");
            }
            return TaskResponse.success(assigned, worker.workerId(), new WorkerAnalyzer().analyze(assigned), 0);
        }, 1, new RetryPolicy(2, 0), WAIT);

        var result = scheduler.schedule(List.of(task), task.recordCount());

        assertEquals(1, result.reassignments());
        assertEquals(List.of(TaskAttempt.Outcome.IO_ERROR, TaskAttempt.Outcome.SUCCESS),
                result.attempts().stream().map(TaskAttempt::outcome).toList());
        assertEquals(REPLACEMENT.workerId(), result.responses().get(0).workerId());
    }

    @Test
    void newCoordinatorResumesMissingWorkAndProducesTheSameSecurityResult() throws Exception {
        var job = UUID.randomUUID();
        var initial = tasks(job);
        var interrupted = new DistributedScheduler(workers(), (worker, task) -> {
            if (task.startIndex() > 0) {
                throw new IOException("Injected worker outage after the first completion");
            }
            return TaskResponse.success(task, worker.workerId(), new WorkerAnalyzer().analyze(task), 0);
        }, 1, new RetryPolicy(1, 0), WAIT, new TaskCheckpointStore(directory));
        assertThrows(TaskExecutionException.class, () -> interrupted.schedule(initial, 2));

        var submitted = new ArrayList<Integer>();
        var resumed = new DistributedScheduler(workers(), (worker, task) -> {
            submitted.add(task.startIndex());
            return TaskResponse.success(task, worker.workerId(), new WorkerAnalyzer().analyze(task), 0);
        }, 1, new RetryPolicy(1, 0), WAIT, new TaskCheckpointStore(directory));
        var recreated = tasks(job);
        var result = resumed.schedule(recreated, 2);

        assertEquals(List.of(1), submitted);
        assertEquals(2, result.responses().size());
        assertEquals(new DistributedScheduler.Progress(2, 2, 1, 0, 0, 0), resumed.progress());
        var actual = new DistributedResultAggregator().aggregate(recreated, result.responses(), 2, 0, 2)
                .securityResult();
        var expected = new SequentialAnalyzer(2).analyze(logs());
        MpiSecurity.requireMatch(expected, actual);
        assertEquals(MpiSecurity.digest(expected), MpiSecurity.digest(actual));
    }

    @Test
    void refusesChangedUnfinishedInputBeforeDispatchingAnyWork() throws Exception {
        var job = UUID.randomUUID();
        var initial = tasks(job);
        var store = new TaskCheckpointStore(directory);
        try (var ignored = store.lockRun()) {
            store.bindPlan(initial);
            var first = initial.get(0);
            store.save(first, TaskResponse.success(first, PRIMARY.workerId(), new WorkerAnalyzer().analyze(first), 0));
        }
        var changedLogs = new ArrayList<>(logs());
        changedLogs.set(1, new LogEntry("2026-01-01 10:00:01", "192.0.2.1", "different", "FAILED"));
        var changedPlan = TaskPartitioner.partitionForJob(changedLogs, 1, ProcessingMode.SEQUENTIAL, 1, 1, 2, job);
        var scheduler = new DistributedScheduler(workers(), (worker, task) -> {
            throw new AssertionError("A mismatched plan must not dispatch work");
        }, 1, new RetryPolicy(1, 0), WAIT, store);

        assertThrows(IOException.class, () -> scheduler.schedule(changedPlan, 2));
    }

    private static WorkerHealthRegistry workers() {
        var registry = new WorkerHealthRegistry(Clock.systemUTC(), Duration.ofMinutes(1));
        registry.register(PRIMARY);
        return registry;
    }

    private static List<com.dsla.distributed.model.DistributedTask> tasks(UUID job) {
        return TaskPartitioner.partitionForJob(logs(), 1, ProcessingMode.SEQUENTIAL, 1, 1, 2, job);
    }

    private static List<LogEntry> logs() {
        return List.of(new LogEntry("2026-01-01 10:00:00", "192.0.2.1", "alice", "FAILED"),
                new LogEntry("2026-01-01 10:00:01", "192.0.2.1", "alice", "FAILED"));
    }
}
