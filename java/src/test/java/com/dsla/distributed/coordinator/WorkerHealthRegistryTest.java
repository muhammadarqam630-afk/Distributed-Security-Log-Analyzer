package com.dsla.distributed.coordinator;

import com.dsla.distributed.model.WorkerEndpoint;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkerHealthRegistryTest {
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final WorkerEndpoint WORKER = WorkerEndpoint.parse("worker-one@127.0.0.1:5001");

    @Test
    void stopsAssigningTasksAtHeartbeatExpiryAndRecoversOnHeartbeat() {
        var clock = new ManualClock();
        var registry = new WorkerHealthRegistry(clock, TIMEOUT, clock::tick);
        var registration = registry.register(WORKER);

        clock.advance(TIMEOUT);
        assertEquals(WorkerHealthRegistry.State.STALE, registry.snapshot().get(0).state());
        assertFalse(registry.startTask(registration));

        assertTrue(registry.heartbeat(registration));
        assertEquals(WorkerHealthRegistry.State.HEALTHY, registry.snapshot().get(0).state());
        assertTrue(registry.startTask(registration));
        registry.finishTask(registration);
    }

    @Test
    void leasesAvoidBusyAndPreviouslyAttemptedWorkersUntilAHealthyFallbackIsNeeded() throws Exception {
        var registry = new WorkerHealthRegistry(new ManualClock(), TIMEOUT);
        var backup = WorkerEndpoint.parse("backup@127.0.0.1:5002");
        registry.register(WORKER);
        var backupRegistration = registry.register(backup);
        try (var preferred = registry.awaitLease(Set.of(WORKER.workerId()), Duration.ZERO).orElseThrow()) {
            assertEquals(backup, preferred.endpoint());
            try (var fallback = registry.awaitLease(Set.of(WORKER.workerId()), Duration.ZERO).orElseThrow()) {
                assertEquals(WORKER, fallback.endpoint());
                assertTrue(registry.awaitLease(Set.of(), Duration.ZERO).isEmpty());
                preferred.markUnavailable();
            }
        }
        try (var next = registry.awaitLease(Set.of(), Duration.ZERO).orElseThrow()) {
            assertEquals(WORKER, next.endpoint());
            assertTrue(registry.awaitLease(Set.of(), Duration.ZERO).isEmpty());
            assertTrue(registry.heartbeat(backupRegistration));
            try (var recovered = registry.awaitLease(Set.of(), Duration.ZERO).orElseThrow()) {
                assertEquals(backup, recovered.endpoint());
            }
        }
    }

    @Test
    void wallClockCorrectionsDoNotChangeHeartbeatExpiry() {
        var clock = new ManualClock();
        var registry = new WorkerHealthRegistry(clock, TIMEOUT, clock::tick);
        registry.register(WORKER);
        clock.now = Instant.EPOCH.plus(Duration.ofDays(1));
        assertEquals(WorkerHealthRegistry.State.HEALTHY, registry.snapshot().get(0).state());

        clock.advance(TIMEOUT);
        clock.now = Instant.EPOCH.minus(Duration.ofDays(1));
        assertEquals(WorkerHealthRegistry.State.STALE, registry.snapshot().get(0).state());
    }

    @Test
    void drainingKeepsActiveTasksAndInvalidatesTheOldSessionAfterRemoval() {
        var registry = new WorkerHealthRegistry(new ManualClock(), TIMEOUT);
        var original = registry.register(WORKER);
        assertTrue(registry.startTask(original));

        registry.drain(original);
        assertEquals(WorkerHealthRegistry.State.DRAINING, registry.snapshot().get(0).state());
        assertFalse(registry.startTask(original));
        assertFalse(registry.heartbeat(original));
        assertEquals(1, registry.snapshot().get(0).activeTasks());

        registry.finishTask(original);
        assertTrue(registry.snapshot().isEmpty());
        var replacement = registry.register(WORKER);
        assertNotEquals(original, replacement);
        assertFalse(registry.heartbeat(original));
        assertTrue(registry.heartbeat(replacement));
    }

    private static final class ManualClock extends Clock {
        private Instant now = Instant.EPOCH;
        private long elapsed;

        long tick() {
            return elapsed;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
            elapsed += duration.toNanos();
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            if (!ZoneOffset.UTC.equals(zone)) {
                throw new IllegalArgumentException("Test clock uses UTC");
            }
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
