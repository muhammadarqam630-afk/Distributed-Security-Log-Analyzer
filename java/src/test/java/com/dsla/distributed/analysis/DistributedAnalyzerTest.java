package com.dsla.distributed.analysis;

import com.dsla.benchmark.ResultValidator;
import com.dsla.distributed.coordinator.WorkerRegistry;
import com.dsla.distributed.model.PartialStatistics;
import com.dsla.distributed.model.ProcessingMode;
import com.dsla.distributed.model.TaskResponse;
import com.dsla.distributed.scheduler.DistributedScheduler;
import com.dsla.distributed.scheduler.RetryPolicy;
import com.dsla.distributed.scheduler.TaskExecutionException;
import com.dsla.model.LogEntry;
import com.dsla.sequential.SequentialAnalyzer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(20)
class DistributedAnalyzerTest {
    private final WorkerRegistry registry = WorkerRegistry.parse("a@127.0.0.1:5001,b@127.0.0.1:5002");
    private DistributedConfiguration config(ProcessingMode mode, int threshold) {
        return new DistributedConfiguration(2, mode, 2, 1, threshold, 2,
                new RetryPolicy(2, 0), 1000, 2000, 4000);
    }
    private List<LogEntry> logs() {
        return Collections.nCopies(6, new LogEntry("2026-12-07 10:00:00", "ip", "admin", "FAILED"));
    }
    private static DistributedScheduler.TaskTransport referenceTransport() {
        // Deterministic simulated transport. Actual TCP coverage is in the network tests.
        return (worker, task) -> TaskResponse.success(task, worker.workerId(),
                PartialStatistics.fromAnalysisResult(new SequentialAnalyzer(task.failureThreshold())
                        .analyze(task.records().stream().map(r -> r.toLogEntry()).toList(), 0)), 10);
    }
    private DistributedAnalyzer analyzer(DistributedConfiguration config, DistributedScheduler.TaskTransport transport) {
        return new DistributedAnalyzer(config, new DistributedScheduler(registry, transport,
                config.maxConcurrentTasks(), config.retryPolicy()));
    }
    @Test void executesPartitionScheduleAndAggregationWithTelemetry() throws Exception {
        var c = config(ProcessingMode.FORK_JOIN, 5);
        var result = analyzer(c, referenceTransport()).execute(logs(), 2);
        assertEquals(3, result.taskCount());
        assertEquals(6, result.inputRecords());
        assertEquals(2, result.readerInvalidRecords());
        assertEquals(2, result.schedule().successfulWorkers().size());
        assertEquals(8, result.securityResult().getTotalLogs());
        assertEquals("Distributed (FORK_JOIN)", result.securityResult().getExecutionMode());
        assertTrue(result.totalExecutionNanos() >= result.schedule().elapsedNanos());
        new ResultValidator().requireMatch(new SequentialAnalyzer(5).analyze(logs(), 2), result.securityResult());
    }
    @Test void passesModeAndThresholdToEveryTask() throws Exception {
        for (ProcessingMode mode : ProcessingMode.values()) {
            var c = config(mode, 3);
            var result = analyzer(c, (worker, task) -> {
                assertEquals(mode, task.mode());
                assertEquals(3, task.failureThreshold());
                assertEquals(2, task.parallelism());
                return referenceTransport().exchange(worker, task);
            }).execute(logs());
            assertEquals(3, result.securityResult().getTotalAlerts());
        }
    }
    @Test void emptyInputDoesNotContactWorkers() throws Exception {
        var result = analyzer(config(ProcessingMode.SEQUENTIAL, 5), (worker, task) -> {
            throw new AssertionError("Empty input must not contact worker");
        }).execute(List.of(), 3);
        assertEquals(0, result.taskCount());
        assertEquals(3, result.securityResult().getInvalidLogs());
        assertTrue(result.schedule().attempts().isEmpty());
    }
    @Test void supportsSequentialReuseWithoutStaleCounts() throws Exception {
        var analyzer = analyzer(config(ProcessingMode.FORK_JOIN, 5), referenceTransport());
        var first = analyzer.execute(logs());
        var second = analyzer.execute(logs().subList(0, 1));
        assertEquals(6, first.securityResult().getFailedLogins());
        assertEquals(1, second.securityResult().getFailedLogins());
        assertEquals(0, second.securityResult().getTotalAlerts());
    }
    @Test void recoversWithOriginalTaskIdentityAndDoesNotDoubleCount() throws Exception {
        var seen = new java.util.concurrent.ConcurrentHashMap<java.util.UUID, com.dsla.distributed.model.DistributedTask>();
        var result = analyzer(config(ProcessingMode.FORK_JOIN, 5), (worker, task) -> {
            var previous = seen.putIfAbsent(task.taskId(), task);
            if (previous != null) assertSame(previous, task);
            if (worker.workerId().equals("a")) throw new IOException("simulated offline worker");
            return referenceTransport().exchange(worker, task);
        }).execute(logs());
        assertEquals(2L, result.schedule().retryAttempts());
        assertEquals(2L, result.schedule().reassignments());
        assertEquals(6, result.securityResult().getFailedLogins());
        assertEquals(3, seen.size());
    }
    @Test void exhaustionDoesNotReturnSuccessfulPartialAnalysis() {
        var analyzer = analyzer(config(ProcessingMode.SEQUENTIAL, 5), (worker, task) -> {
            throw new IOException("simulated unavailable worker");
        });
        var failure = assertThrows(TaskExecutionException.class, () -> analyzer.execute(logs()));
        assertEquals(2, failure.attempts().size());
    }
    @Test void rejectsNegativeInvalidCountAndOverflowBeforeNetwork() {
        var calls = new AtomicInteger();
        var analyzer = analyzer(config(ProcessingMode.SEQUENTIAL, 5), (worker, task) -> {
            calls.incrementAndGet();
            return referenceTransport().exchange(worker, task);
        });
        assertThrows(IllegalArgumentException.class, () -> analyzer.execute(logs(), -1));
        assertThrows(ArithmeticException.class, () -> analyzer.execute(logs(), Integer.MAX_VALUE));
        assertEquals(0, calls.get());
    }
    @Test void preInterruptedCallerIsPreserved() {
        var analyzer = analyzer(config(ProcessingMode.SEQUENTIAL, 5), referenceTransport());
        Thread.currentThread().interrupt();
        try {
            assertThrows(InterruptedException.class, () -> analyzer.execute(logs()));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
    }
    @Test void convenienceAnalyzeUsesConfiguredThresholdAndReaderInvalidArgument() throws Exception {
        var analyzer = analyzer(config(ProcessingMode.SEQUENTIAL, 3), referenceTransport());
        var result = analyzer.analyze(logs().subList(0, 3), 2);
        assertEquals(5, result.getTotalLogs());
        assertEquals(3, result.getTotalAlerts());
    }
}
