package com.dsla.distributed.coordinator;

import com.dsla.distributed.model.WorkerEndpoint;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(15)
class ConcurrentLeaseStressTest {
    @Test
    void neverAssignsAWorkerToTwoConcurrentLeases() throws Exception {
        var registry = new WorkerHealthRegistry(Clock.systemUTC(), Duration.ofMinutes(1));
        registry.register(new WorkerEndpoint("a", "127.0.0.1", 5001));
        registry.register(new WorkerEndpoint("b", "127.0.0.1", 5002));
        var active = ConcurrentHashMap.<String>newKeySet();
        var completed = new AtomicInteger();
        var pool = Executors.newFixedThreadPool(8);
        try {
            var tasks = new ArrayList<Future<?>>();
            for (int t = 0; t < 8; t++) {
                tasks.add(pool.submit(() -> {
                    for (int i = 0; i < 100; i++) {
                        try (var lease = registry.awaitLease(Set.of(), Duration.ofSeconds(3)).orElseThrow()) {
                            String worker = lease.endpoint().workerId();
                            assertTrue(active.add(worker));
                            assertTrue(active.remove(worker));
                            completed.incrementAndGet();
                        }
                    }
                    return null;
                }));
            }
            for (var task : tasks) {
                task.get(10, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
        assertEquals(800, completed.get());
        assertTrue(registry.snapshot().stream().allMatch(worker -> worker.activeTasks() == 0));
    }
}
