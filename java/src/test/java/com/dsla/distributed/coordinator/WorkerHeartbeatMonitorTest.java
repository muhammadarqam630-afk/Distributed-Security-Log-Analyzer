package com.dsla.distributed.coordinator;

import com.dsla.distributed.model.WorkerEndpoint;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.time.Clock;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(10)
class WorkerHeartbeatMonitorTest {
    private static final WorkerEndpoint ENDPOINT = WorkerEndpoint.parse("worker@127.0.0.1:5101");

    @Test
    void pendingWorkersAreAssignedOnlyAfterTheFirstProbeAndDrainAfterTheLastTask() throws Exception {
        var registry = new WorkerHealthRegistry(Clock.systemUTC(), Duration.ofSeconds(10));
        var probeStarted = new CountDownLatch(1);
        var probeMaySucceed = new CountDownLatch(1);
        try (var monitor = new WorkerHeartbeatMonitor(registry, worker -> {
            probeStarted.countDown();
            probeMaySucceed.await();
        }, Duration.ofSeconds(1), 1)) {
            var registration = monitor.register(ENDPOINT);
            assertTrue(probeStarted.await(2, TimeUnit.SECONDS));
            var pending = registry.snapshot().get(0);
            assertEquals(WorkerHealthRegistry.State.UNVERIFIED, pending.state());
            assertTrue(pending.lastHeartbeat().isEmpty());
            assertTrue(registry.awaitLease(Set.of(), Duration.ZERO).isEmpty());

            probeMaySucceed.countDown();
            try (var lease = registry.awaitLease(Set.of(), Duration.ofSeconds(2)).orElseThrow()) {
                assertEquals(ENDPOINT, lease.endpoint());
                monitor.drain(registration);
                assertEquals(WorkerHealthRegistry.State.DRAINING, registry.snapshot().get(0).state());
                assertTrue(registry.awaitLease(Set.of(), Duration.ZERO).isEmpty());
            }
            assertTrue(registry.snapshot().isEmpty());
        }
    }

    @Test
    void aClosedMonitorCannotRegisterNewWorkers() {
        var registry = new WorkerHealthRegistry(Clock.systemUTC(), Duration.ofSeconds(10));
        var monitor = new WorkerHeartbeatMonitor(registry, worker -> {}, Duration.ofSeconds(1), 1);
        monitor.close();
        assertThrows(IllegalStateException.class, () -> monitor.register(ENDPOINT));
    }
}
