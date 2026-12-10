package com.dsla.desktop.backend;

import com.dsla.distributed.coordinator.WorkerHealthRegistry;
import com.dsla.distributed.scheduler.DistributedScheduler;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Immutable observations for one desktop worker run. */
public record WorkerSnapshot(Instant observedAt, List<Worker> workers, DistributedScheduler.Progress progress,
                             long successfulProbes, long failedProbes, boolean finished) {
    public record Worker(String id, String endpoint, WorkerHealthRegistry.State state,
                         Optional<Instant> heartbeat, int activeTasks) {
        public Worker {
            Objects.requireNonNull(state);
            Objects.requireNonNull(heartbeat);
            if (id.isBlank() || endpoint.isBlank() || activeTasks < 0) {
                throw new IllegalArgumentException("Invalid worker observation");
            }
        }
    }

    public WorkerSnapshot {
        Objects.requireNonNull(observedAt);
        Objects.requireNonNull(progress);
        workers = List.copyOf(workers);
        if (workers.size() > 64 || successfulProbes < 0 || failedProbes < 0
                || progress.restored() < 0 || progress.completed() < progress.restored()
                || progress.total() < progress.completed() || progress.failures() < 0
                || progress.retries() < 0 || progress.reassignments() < 0) {
            throw new IllegalArgumentException("Invalid worker snapshot");
        }
    }
}
