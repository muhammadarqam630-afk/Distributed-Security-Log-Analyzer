package com.dsla.distributed.analysis;

import com.dsla.distributed.coordinator.WorkerClient;
import com.dsla.distributed.coordinator.WorkerRegistry;
import com.dsla.distributed.coordinator.WorkerHealthRegistry;
import com.dsla.distributed.scheduler.DistributedScheduler;
import com.dsla.distributed.scheduler.TaskPartitioner;
import com.dsla.distributed.scheduler.TaskCheckpointStore;
import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** End-to-end distributed analysis. No successful partial result on worker exhaustion. */
public final class DistributedAnalyzer {
    private final DistributedConfiguration configuration;
    private final DistributedScheduler scheduler;
    private final UUID checkpointJob;
    private final DistributedResultAggregator aggregator = new DistributedResultAggregator();
    private final java.util.concurrent.atomic.AtomicBoolean running = new java.util.concurrent.atomic.AtomicBoolean();

    public DistributedAnalyzer(DistributedConfiguration configuration, WorkerRegistry registry) {
        this(configuration, registry, client(configuration));
    }

    public DistributedAnalyzer(DistributedConfiguration configuration, WorkerRegistry registry, WorkerClient client) {
        this(configuration, new DistributedScheduler(registry, client,
                configuration.maxConcurrentTasks(), configuration.retryPolicy()));
    }

    public DistributedAnalyzer(DistributedConfiguration configuration, WorkerHealthRegistry workers, Duration workerWait) {
        this(configuration, workers, workerWait, client(configuration));
    }

    public DistributedAnalyzer(DistributedConfiguration configuration, WorkerHealthRegistry workers, Duration workerWait,
                               WorkerClient client) {
        this(configuration, new DistributedScheduler(workers, client::exchange,
                configuration.maxConcurrentTasks(), configuration.retryPolicy(), workerWait));
    }

    public DistributedAnalyzer(DistributedConfiguration configuration, WorkerHealthRegistry workers, Duration workerWait,
                               Path checkpointDirectory, UUID checkpointJob) throws IOException {
        this(configuration, workers, workerWait, checkpointDirectory, checkpointJob, client(configuration));
    }

    public DistributedAnalyzer(DistributedConfiguration configuration, WorkerHealthRegistry workers, Duration workerWait,
                               Path checkpointDirectory, UUID checkpointJob, WorkerClient client) throws IOException {
        this(configuration, new DistributedScheduler(workers, client::exchange,
                configuration.maxConcurrentTasks(), configuration.retryPolicy(), workerWait,
                new TaskCheckpointStore(checkpointDirectory)), Objects.requireNonNull(checkpointJob));
    }

    DistributedAnalyzer(DistributedConfiguration configuration, DistributedScheduler scheduler) {
        this(configuration, scheduler, null);
    }

    private DistributedAnalyzer(DistributedConfiguration configuration, DistributedScheduler scheduler,
                                UUID checkpointJob) {
        this.configuration = Objects.requireNonNull(configuration);
        this.scheduler = Objects.requireNonNull(scheduler);
        this.checkpointJob = checkpointJob;
    }

    private static WorkerClient client(DistributedConfiguration configuration) {
        return new WorkerClient(configuration.connectTimeoutMs(), configuration.readTimeoutMs(),
                configuration.operationTimeoutMs());
    }

    public DistributedConfiguration configuration() { return configuration; }
    public DistributedScheduler.Progress progress() { return scheduler.progress(); }

    public DistributedExecutionResult execute(List<LogEntry> logs) throws IOException, InterruptedException {
        return execute(logs, 0);
    }

    public DistributedExecutionResult execute(List<LogEntry> logs, int readerInvalidRecords)
            throws IOException, InterruptedException {
        Objects.requireNonNull(logs);
        if (readerInvalidRecords < 0) throw new IllegalArgumentException("Negative reader-invalid count");
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException("Analysis interrupted");
        if (!running.compareAndSet(false, true)) throw new IllegalStateException("Analysis already running");
        try {
            long started = System.nanoTime();
            int expectedRecords = logs.size();
            Math.addExact(expectedRecords, readerInvalidRecords);
            var tasks = checkpointJob == null
                    ? TaskPartitioner.partition(logs, configuration.partitionSize(), configuration.mode(),
                            configuration.workerParallelism(), configuration.taskThreshold(), configuration.failureThreshold())
                    : TaskPartitioner.partitionForJob(logs, configuration.partitionSize(), configuration.mode(),
                            configuration.workerParallelism(), configuration.taskThreshold(),
                            configuration.failureThreshold(), checkpointJob);
            long partitionNanos = elapsed(started);
            var schedule = scheduler.schedule(tasks, expectedRecords);
            var aggregation = aggregator.aggregate(tasks, schedule.responses(), expectedRecords,
                    readerInvalidRecords, configuration.failureThreshold());
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException("Analysis interrupted");
            long totalNanos = elapsed(started);
            AnalysisResult result = aggregation.securityResult();
            result.setExecutionMode("Distributed (" + configuration.mode() + ")");
            result.setExecutionTimeNanos(totalNanos);
            return new DistributedExecutionResult(configuration, result, aggregation.mergedStatistics(), schedule,
                    readerInvalidRecords, partitionNanos, aggregation.mergeNanos(),
                    aggregation.globalDetectionNanos(), totalNanos);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw e;
        } finally {
            running.set(false);
        }
    }

    public AnalysisResult analyze(List<LogEntry> logs) throws IOException, InterruptedException {
        return execute(logs).securityResult();
    }
    /** Second argument is the reader-invalid count, not the security threshold. */
    public AnalysisResult analyze(List<LogEntry> logs, int readerInvalidRecords)
            throws IOException, InterruptedException {
        return execute(logs, readerInvalidRecords).securityResult();
    }
    private static long elapsed(long started) { return Math.max(0L, System.nanoTime() - started); }
}
