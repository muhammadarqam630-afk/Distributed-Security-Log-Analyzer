package com.dsla.distributed.analysis;

import com.dsla.distributed.coordinator.WorkerClient;
import com.dsla.distributed.coordinator.WorkerRegistry;
import com.dsla.distributed.scheduler.DistributedScheduler;
import com.dsla.distributed.scheduler.TaskPartitioner;
import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

/** End-to-end distributed analysis. No successful partial result on worker exhaustion. */
public final class DistributedAnalyzer {
    private final DistributedConfiguration configuration;
    private final DistributedScheduler scheduler;
    private final DistributedResultAggregator aggregator = new DistributedResultAggregator();
    private final java.util.concurrent.atomic.AtomicBoolean running = new java.util.concurrent.atomic.AtomicBoolean();

    public DistributedAnalyzer(DistributedConfiguration configuration, WorkerRegistry registry) {
        this(configuration, new DistributedScheduler(registry,
                new WorkerClient(configuration.connectTimeoutMs(), configuration.readTimeoutMs(),
                        configuration.operationTimeoutMs()), configuration.maxConcurrentTasks(),
                configuration.retryPolicy()));
    }

    // Test injection: production callers use the registry constructor.
    DistributedAnalyzer(DistributedConfiguration configuration, DistributedScheduler scheduler) {
        this.configuration = Objects.requireNonNull(configuration);
        this.scheduler = Objects.requireNonNull(scheduler);
    }

    public DistributedConfiguration configuration() { return configuration; }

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
            var tasks = TaskPartitioner.partition(logs, configuration.partitionSize(), configuration.mode(),
                    configuration.workerParallelism(), configuration.taskThreshold(), configuration.failureThreshold());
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
