package com.dsla.distributed.scheduler;

import com.dsla.distributed.coordinator.WorkerClient;
import com.dsla.distributed.coordinator.WorkerHealthRegistry;
import com.dsla.distributed.model.ProcessingMode;
import com.dsla.distributed.model.WorkerEndpoint;
import com.dsla.distributed.worker.WorkerServer;
import com.dsla.model.LogEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.net.InetAddress;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Timeout(15)
class LiveSchedulerNetworkFailureTest {
    @Test
    void aStoppedPrimaryIsQuarantinedAndItsWorkIsRetriedOnAnActualSecondary() throws Exception {
        var loopback = InetAddress.getByName("127.0.0.1");
        var client = new WorkerClient(100, 250, 1000);
        var registry = new WorkerHealthRegistry(Clock.systemUTC(), Duration.ofSeconds(10));
        try (var backup = worker("backup", loopback)) {
            backup.start();
            try (var primary = worker("primary", loopback)) {
                primary.start();
                var endpoint = new WorkerEndpoint("primary", "127.0.0.1", primary.port());
                client.probe(endpoint);
                registry.register(endpoint);
            }
            var endpoint = new WorkerEndpoint("backup", "127.0.0.1", backup.port());
            client.probe(endpoint);
            registry.register(endpoint);
            var logs = List.of(new LogEntry("2026-01-01 10:00:00", "192.0.2.1", "alice", "FAILED"));
            var tasks = TaskPartitioner.partition(logs, 1, ProcessingMode.SEQUENTIAL, 1, 1, 2);
            var scheduler = new DistributedScheduler(registry, client::exchange, 1,
                    new RetryPolicy(2, 0), Duration.ofSeconds(2));

            var result = scheduler.schedule(tasks, 1);
            assertEquals(new DistributedScheduler.Progress(1, 1, 0, 1, 1, 1), scheduler.progress());

            assertEquals(List.of("primary", "backup"), result.attempts().stream().map(TaskAttempt::workerId).toList());
            assertEquals(List.of(TaskAttempt.Outcome.IO_ERROR, TaskAttempt.Outcome.SUCCESS),
                    result.attempts().stream().map(TaskAttempt::outcome).toList());
            assertEquals("backup", result.responses().get(0).workerId());
            assertEquals(WorkerHealthRegistry.State.STALE, registry.snapshot().stream()
                    .filter(worker -> worker.endpoint().workerId().equals("primary"))
                    .findFirst().orElseThrow().state());
        }
    }

    private static WorkerServer worker(String id, InetAddress address) {
        return new WorkerServer(id, address, 0, 1, 4, 2, 1000, 2000, 500);
    }
}
