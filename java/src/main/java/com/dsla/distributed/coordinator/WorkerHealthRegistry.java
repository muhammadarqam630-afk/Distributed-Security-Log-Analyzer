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
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.LongSupplier;

/** Coordinator-side lifecycle state for dynamically registered workers. */
public final class WorkerHealthRegistry {
    public enum State { UNVERIFIED, HEALTHY, STALE, DRAINING }

    public record Registration(String workerId, UUID sessionId) {}
    public record Health(WorkerEndpoint endpoint, State state, Optional<Instant> lastHeartbeat, int activeTasks) {}

    private final Clock clock;
    private final long heartbeatTimeoutNanos;
    private final LongSupplier ticker;
    private final Map<String, Worker> workers = new LinkedHashMap<>();

    public WorkerHealthRegistry(Clock clock, Duration heartbeatTimeout) {
        this(clock, heartbeatTimeout, System::nanoTime);
    }

    WorkerHealthRegistry(Clock clock, Duration heartbeatTimeout, LongSupplier ticker) {
        this.clock = Objects.requireNonNull(clock, "Clock");
        this.ticker = Objects.requireNonNull(ticker, "Monotonic ticker");
        this.heartbeatTimeoutNanos = Objects.requireNonNull(heartbeatTimeout, "Heartbeat timeout").toNanos();
        if (heartbeatTimeoutNanos < 1) {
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
        workers.put(endpoint.workerId(), new Worker(endpoint, registration, lastHeartbeat, ticker.getAsLong()));
        notifyAll();
        return registration;
    }

    public synchronized boolean heartbeat(Registration registration) {
        var worker = find(registration);
        if (worker == null || worker.draining) {
            return false;
        }
        worker.lastHeartbeat = clock.instant();
        worker.lastHeartbeatTick = ticker.getAsLong();
        worker.unavailable = false;
        notifyAll();
        return true;
    }

    public synchronized List<Health> snapshot() {
        long now = ticker.getAsLong();
        return workers.values().stream()
                .map(worker -> new Health(worker.endpoint, stateOf(worker, now),
                        Optional.ofNullable(worker.lastHeartbeat), worker.activeTasks))
                .toList();
    }

    public synchronized boolean startTask(Registration registration) {
        var worker = find(registration);
        if (worker == null || stateOf(worker, ticker.getAsLong()) != State.HEALTHY) {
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
        notifyAll();
    }

    /** Stops new assignments immediately. Outstanding assignments may finish. */
    public synchronized void drain(Registration registration) {
        var worker = find(registration);
        if (worker != null) {
            worker.draining = true;
            removeIfDrained(worker);
            notifyAll();
        }
    }

    /** Waits for a healthy, idle worker while preferring a worker outside the given set. */
    public synchronized Optional<Lease> awaitLease(Set<String> previouslyTried, Duration timeout)
            throws InterruptedException {
        var avoided = Set.copyOf(previouslyTried);
        if (timeout.isNegative() || timeout.compareTo(Duration.ofMinutes(5)) > 0) {
            throw new IllegalArgumentException("Worker wait must be between zero and five minutes");
        }
        long budget = timeout.toNanos();
        long start = System.nanoTime();
        while (true) {
            if (Thread.interrupted()) {
                throw new InterruptedException("Worker assignment interrupted");
            }
            var worker = selectWorker(avoided);
            if (worker != null) {
                worker.activeTasks++;
                workers.remove(worker.endpoint.workerId());
                workers.put(worker.endpoint.workerId(), worker);
                return Optional.of(new Lease(this, worker.endpoint, worker.registration));
            }
            long remaining = budget - (System.nanoTime() - start);
            if (remaining <= 0) {
                return Optional.empty();
            }
            TimeUnit.NANOSECONDS.timedWait(this, remaining);
        }
    }

    private Worker selectWorker(Set<String> avoided) {
        long now = ticker.getAsLong();
        Worker fallback = null;
        for (var worker : workers.values()) {
            if (worker.activeTasks == 0 && stateOf(worker, now) == State.HEALTHY) {
                if (!avoided.contains(worker.endpoint.workerId())) {
                    return worker;
                }
                if (fallback == null) {
                    fallback = worker;
                }
            }
        }
        return fallback;
    }

    private synchronized void markUnavailable(Registration registration) {
        var worker = find(registration);
        if (worker != null) {
            worker.unavailable = true;
        }
    }

    public static final class Lease implements AutoCloseable {
        private final WorkerHealthRegistry registry;
        private final WorkerEndpoint endpoint;
        private final Registration registration;
        private final AtomicBoolean closed = new AtomicBoolean();

        private Lease(WorkerHealthRegistry registry, WorkerEndpoint endpoint, Registration registration) {
            this.registry = registry;
            this.endpoint = endpoint;
            this.registration = registration;
        }

        public WorkerEndpoint endpoint() {
            return endpoint;
        }

        public void markUnavailable() {
            if (!closed.get()) {
                registry.markUnavailable(registration);
            }
        }

        @Override
        public void close() {
            if (closed.compareAndSet(false, true)) {
                registry.finishTask(registration);
            }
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

    private State stateOf(Worker worker, long now) {
        if (worker.draining) {
            return State.DRAINING;
        }
        if (worker.lastHeartbeat == null) {
            return State.UNVERIFIED;
        }
        return worker.unavailable || now - worker.lastHeartbeatTick >= heartbeatTimeoutNanos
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
        private long lastHeartbeatTick;
        private int activeTasks;
        private boolean draining;
        private boolean unavailable;

        private Worker(WorkerEndpoint endpoint, Registration registration, Instant lastHeartbeat, long lastHeartbeatTick) {
            this.endpoint = endpoint;
            this.registration = registration;
            this.lastHeartbeat = lastHeartbeat;
            this.lastHeartbeatTick = lastHeartbeatTick;
        }
    }
}
