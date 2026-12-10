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
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Executes local desktop workers through the production heartbeat-aware scheduler. */
final class MonitoredWorkerRun {
    private MonitoredWorkerRun() {}

    static AnalysisResult execute(RunRequest request, List<LogEntry> input, int invalid,
                                  List<Worker> endpoints, Path directory, PrintStream output) throws Exception {
        return execute(request, input, invalid, endpoints, directory, output, new WorkerClient());
    }

    static AnalysisResult execute(RunRequest request, List<LogEntry> input, int invalid,
                                  List<Worker> endpoints, Path directory, PrintStream output,
                                  WorkerClient client) throws Exception {
        var configuration = new DistributedConfiguration(request.chunk(), ProcessingMode.SEQUENTIAL,
                1, request.chunk(), request.threshold(), endpoints.size(), RetryPolicy.defaults(),
                3000, 10000, 15000);
        var health = new WorkerHealthRegistry(Clock.systemUTC(), Duration.ofSeconds(5));
        try (var heartbeat = new WorkerHeartbeatMonitor(health, client::probe,
                Duration.ofMillis(500), endpoints.size())) {
            for (var endpoint : endpoints) {
                heartbeat.register(new WorkerEndpoint(endpoint.id(), endpoint.host(), endpoint.port()));
            }
            var analyzer = new DistributedAnalyzer(configuration, health, Duration.ofSeconds(10), client);
            var sampler = Executors.newSingleThreadScheduledExecutor(task -> {
                var thread = new Thread(task, "dsla-desktop-worker-monitor");
                thread.setDaemon(true);
                return thread;
            });
            var sampleLock = new Object();
            sampler.scheduleAtFixedRate(() -> {
                synchronized (sampleLock) {
                    if (!sampler.isShutdown()) publish(directory, health, heartbeat, analyzer, false, output);
                }
            }, 0, 250, TimeUnit.MILLISECONDS);
            com.dsla.distributed.analysis.DistributedExecutionResult result;
            try {
                result = analyzer.execute(input, invalid);
            } finally {
                sampler.shutdown();
                synchronized (sampleLock) {
                    publish(directory, health, heartbeat, analyzer, true, output);
                }
            }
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
            output.printf(java.util.Locale.ROOT, "Distributed performance | scheduling ms=%.3f | peak exchanges=%d%n",
                    schedule.elapsedMilliseconds(), schedule.peakConcurrentExchanges());
            try {
                writeAttempts(directory, schedule);
            } catch (IOException unavailable) {
                output.println("Could not export worker attempt evidence.");
            }
            return result.securityResult();
        }
    }

    private static void writeAttempts(Path directory, com.dsla.distributed.scheduler.ScheduleResult schedule)
            throws IOException {
        Path attempts = directory.resolve("worker-attempts.csv");
        if (Files.exists(attempts)) attempts = Files.createTempFile(directory, "worker-attempts-", ".csv");
        try (var writer = Files.newBufferedWriter(attempts)) {
            writer.write("task_index,attempt,worker,previous_worker,outcome,elapsed_ns\n");
            int previousTask = -1;
            String previousWorker = "";
            for (var attempt : schedule.attempts()) {
                if (attempt.taskIndex() != previousTask) previousWorker = "";
                writer.write(attempt.taskIndex() + "," + attempt.attemptNumber() + "," + attempt.workerId()
                        + "," + previousWorker + "," + attempt.outcome() + "," + attempt.elapsedNanos() + "\n");
                previousTask = attempt.taskIndex();
                previousWorker = attempt.workerId();
            }
        }
    }

    private static void publish(Path directory, WorkerHealthRegistry health, WorkerHeartbeatMonitor heartbeat,
                                DistributedAnalyzer analyzer, boolean finished, PrintStream output) {
        var workers = health.snapshot().stream().map(worker -> new WorkerSnapshot.Worker(
                worker.endpoint().workerId(), worker.endpoint().host() + ":" + worker.endpoint().port(),
                worker.state(), worker.lastHeartbeat(), worker.activeTasks())).toList();
        var counts = heartbeat.probeCounts();
        try {
            WorkerSnapshotFile.write(directory, new WorkerSnapshot(Instant.now(), workers, analyzer.progress(),
                    counts.successful(), counts.failed(), finished));
        } catch (IOException unavailable) {
            output.println("Could not publish worker monitoring snapshot.");
        }
    }
}
