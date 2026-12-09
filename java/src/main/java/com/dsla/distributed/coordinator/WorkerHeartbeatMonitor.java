package com.dsla.distributed.coordinator;

import com.dsla.distributed.model.WorkerEndpoint;
import com.dsla.distributed.coordinator.WorkerHealthRegistry.Registration;

import java.io.IOException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAdder;

/** Owns bounded periodic probes for the workers registered with a coordinator. */
public final class WorkerHeartbeatMonitor implements AutoCloseable {
    @FunctionalInterface
    public interface Probe {
        void check(WorkerEndpoint endpoint) throws IOException, InterruptedException;
    }

    private final WorkerHealthRegistry registry;
    private final Probe probe;
    private final long intervalMillis;
    private final ScheduledThreadPoolExecutor executor;
    private final Map<Registration, ScheduledFuture<?>> scheduled = new LinkedHashMap<>();
    private final LongAdder successfulProbes = new LongAdder();
    private final LongAdder failedProbes = new LongAdder();
    private boolean closed;

    public WorkerHeartbeatMonitor(WorkerHealthRegistry registry, Probe probe, Duration interval,
                                  int concurrentProbes) {
        this.registry = Objects.requireNonNull(registry, "Worker registry");
        this.probe = Objects.requireNonNull(probe, "Heartbeat probe");
        this.intervalMillis = Objects.requireNonNull(interval, "Probe interval").toMillis();
        if (intervalMillis < 1 || concurrentProbes < 1 || concurrentProbes > WorkerRegistry.MAX_WORKERS) {
            throw new IllegalArgumentException("Probe interval and concurrency must be positive and bounded");
        }
        this.executor = new ScheduledThreadPoolExecutor(concurrentProbes, action -> {
            var thread = new Thread(action, "dsla-worker-heartbeat");
            thread.setDaemon(true);
            return thread;
        });
        executor.setRemoveOnCancelPolicy(true);
    }

    public synchronized Registration register(WorkerEndpoint endpoint) {
        if (closed) {
            throw new IllegalStateException("Heartbeat monitor is closed");
        }
        Registration registration = registry.registerPending(endpoint);
        var task = executor.scheduleWithFixedDelay(() -> check(endpoint, registration),
                0, intervalMillis, TimeUnit.MILLISECONDS);
        scheduled.put(registration, task);
        return registration;
    }

    public synchronized void drain(Registration registration) {
        registry.drain(registration);
        var task = scheduled.remove(registration);
        if (task != null) {
            task.cancel(true);
        }
    }

    public record ProbeCounts(long successful, long failed) {}

    public ProbeCounts probeCounts() {
        return new ProbeCounts(successfulProbes.sum(), failedProbes.sum());
    }

    private void check(WorkerEndpoint endpoint, Registration registration) {
        try {
            probe.check(endpoint);
            successfulProbes.increment();
            registry.heartbeat(registration);
        } catch (IOException unavailable) {
            failedProbes.increment();
            // Missing heartbeats expire naturally, and the next probe can restore availability.
        } catch (InterruptedException cancelled) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        for (var registration : scheduled.keySet()) {
            registry.drain(registration);
        }
        scheduled.clear();
        executor.shutdownNow();
    }
}
