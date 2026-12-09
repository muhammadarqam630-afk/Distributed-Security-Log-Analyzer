package com.dsla.distributed.coordinator;

import com.dsla.distributed.model.WorkerEndpoint;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Coordinator-side lifecycle state for dynamically registered workers. */
public final class WorkerHealthRegistry {
    public enum State { UNVERIFIED, HEALTHY, STALE, DRAINING }

    public record Registration(String workerId, UUID sessionId) {}
    public record Health(WorkerEndpoint endpoint, State state, Optional<Instant> lastHeartbeat, int activeTasks) {}

    private final Clock clock;
    private final Duration heartbeatTimeout;
    private final Map<String, Worker> workers = new LinkedHashMap<>();

    public WorkerHealthRegistry(Clock clock, Duration heartbeatTimeout) {
        this.clock = Objects.requireNonNull(clock, "Clock");
        this.heartbeatTimeout = Objects.requireNonNull(heartbeatTimeout, "Heartbeat timeout");
        if (heartbeatTimeout.isNegative() || heartbeatTimeout.isZero()) {
            throw new IllegalArgumentException("Heartbeat timeout must be positive");
        }
    }

    public synchronized Registration register(WorkerEndpoint endpoint) {
        return register(endpoint, clock.instant());
    }

    synchronized Registration registerPending(WorkerEndpoint endpoint) {
        return register(endpoint, null);
    }

    private Registration register(WorkerEndpoint endpoint, Instant lastHeartbeat) {
        Objects.requireNonNull(endpoint, "Worker endpoint");
        if (workers.size() >= WorkerRegistry.MAX_WORKERS
                || workers.containsKey(endpoint.workerId())
                || workers.values().stream().anyMatch(worker ->
                        worker.endpoint.addressKey().equals(endpoint.addressKey()))) {
            throw new IllegalArgumentException("Worker registry is full or the worker is already registered");
        }

        var registration = new Registration(endpoint.workerId(), UUID.randomUUID());
        workers.put(endpoint.workerId(), new Worker(endpoint, registration, lastHeartbeat));
        return registration;
    }

    public synchronized boolean heartbeat(Registration registration) {
        var worker = find(registration);
        if (worker == null || worker.draining) {
            return false;
        }
        worker.lastHeartbeat = clock.instant();
        return true;
    }

    public synchronized List<Health> snapshot() {
        var now = clock.instant();
        return workers.values().stream()
                .map(worker -> new Health(worker.endpoint, stateOf(worker, now),
                        Optional.ofNullable(worker.lastHeartbeat), worker.activeTasks))
                .toList();
    }

    public synchronized boolean startTask(Registration registration) {
        var worker = find(registration);
        if (worker == null || stateOf(worker, clock.instant()) != State.HEALTHY) {
            return false;
        }
        worker.activeTasks = Math.incrementExact(worker.activeTasks);
        return true;
    }

    public synchronized void finishTask(Registration registration) {
        var worker = require(registration);
        if (worker.activeTasks == 0) {
            throw new IllegalStateException("Worker has no active tasks");
        }
        worker.activeTasks--;
        removeIfDrained(worker);
    }

    /** Stops new assignments immediately. Outstanding assignments may finish. */
    public synchronized void drain(Registration registration) {
        var worker = find(registration);
        if (worker != null) {
            worker.draining = true;
            removeIfDrained(worker);
        }
    }

    private Worker require(Registration registration) {
        var worker = find(registration);
        if (worker == null) {
            throw new NoSuchElementException("Worker registration is no longer active");
        }
        return worker;
    }

    private Worker find(Registration registration) {
        Objects.requireNonNull(registration, "Worker registration");
        var worker = workers.get(registration.workerId());
        return worker != null && worker.registration.equals(registration) ? worker : null;
    }

    private State stateOf(Worker worker, Instant now) {
        if (worker.draining) {
            return State.DRAINING;
        }
        if (worker.lastHeartbeat == null) {
            return State.UNVERIFIED;
        }
        return Duration.between(worker.lastHeartbeat, now).compareTo(heartbeatTimeout) >= 0
                ? State.STALE : State.HEALTHY;
    }

    private void removeIfDrained(Worker worker) {
        if (worker.draining && worker.activeTasks == 0) {
            workers.remove(worker.endpoint.workerId());
        }
    }

    private static final class Worker {
        private final WorkerEndpoint endpoint;
        private final Registration registration;
        private Instant lastHeartbeat;
        private int activeTasks;
        private boolean draining;

        private Worker(WorkerEndpoint endpoint, Registration registration, Instant lastHeartbeat) {
            this.endpoint = endpoint;
            this.registration = registration;
            this.lastHeartbeat = lastHeartbeat;
        }
    }
}
