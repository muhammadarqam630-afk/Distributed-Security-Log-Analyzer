package com.dsla.desktop.backend;

import com.dsla.benchmark.phase6.DistributedEngine.Worker;
import com.dsla.distributed.analysis.DistributedAnalyzer;
import com.dsla.distributed.analysis.DistributedConfiguration;
import com.dsla.distributed.coordinator.WorkerClient;
import com.dsla.distributed.coordinator.WorkerHealthRegistry;
import com.dsla.distributed.coordinator.WorkerHeartbeatMonitor;
import com.dsla.distributed.model.ProcessingMode;
import com.dsla.distributed.model.WorkerEndpoint;
import com.dsla.distributed.scheduler.RetryPolicy;
import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;

import java.io.PrintStream;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

/** Executes local desktop workers through the production heartbeat-aware scheduler. */
final class MonitoredWorkerRun {
    private MonitoredWorkerRun() {}

    static AnalysisResult execute(RunRequest request, List<LogEntry> input, int invalid,
                                  List<Worker> endpoints, PrintStream output) throws Exception {
        var configuration = new DistributedConfiguration(request.chunk(), ProcessingMode.SEQUENTIAL,
                1, request.chunk(), request.threshold(), endpoints.size(), RetryPolicy.defaults(),
                3000, 10000, 15000);
        var client = new WorkerClient();
        var health = new WorkerHealthRegistry(Clock.systemUTC(), Duration.ofSeconds(5));
        try (var heartbeat = new WorkerHeartbeatMonitor(health, client::probe,
                Duration.ofMillis(500), endpoints.size())) {
            for (var endpoint : endpoints) {
                heartbeat.register(new WorkerEndpoint(endpoint.id(), endpoint.host(), endpoint.port()));
            }
            var result = new DistributedAnalyzer(configuration, health, Duration.ofSeconds(10), client)
                    .execute(input, invalid);
            var counts = heartbeat.probeCounts();
            output.printf("Heartbeat probes | successful=%d | failed=%d%n", counts.successful(), counts.failed());
            for (var worker : health.snapshot()) {
                output.printf("Worker %s | state=%s | last heartbeat=%s | active tasks=%d%n",
                        worker.endpoint().workerId(), worker.state(),
                        worker.lastHeartbeat().map(Object::toString).orElse("pending"), worker.activeTasks());
            }
            var schedule = result.schedule();
            output.printf("Distributed tasks | completed=%d | failed attempts=%d | retries=%d | reassignments=%d%n",
                    result.taskCount(), schedule.failedAttempts(), schedule.retryAttempts(), schedule.reassignments());
            return result.securityResult();
        }
    }
}
