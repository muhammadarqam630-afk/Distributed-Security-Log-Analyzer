package com.dsla.distributed.scheduler;

import com.dsla.distributed.coordinator.WorkerClient;
import com.dsla.distributed.coordinator.WorkerRegistry;
import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.PartialStatistics;
import com.dsla.distributed.model.ProcessingMode;
import com.dsla.distributed.model.WorkerEndpoint;
import com.dsla.distributed.worker.WorkerServer;
import com.dsla.model.LogEntry;
import com.dsla.sequential.SequentialAnalyzer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.net.InetAddress;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(30)
class DistributedSchedulerNetworkTest {
    private WorkerServer server(String id, int limit) throws Exception {
        return new WorkerServer(id, InetAddress.getByAddress(new byte[]{127,0,0,1}),
                0, 2, 8, limit, 3000, 10000, 1000);
    }
    private WorkerEndpoint endpoint(WorkerServer worker) {
        return new WorkerEndpoint(worker.workerId(), "127.0.0.1", worker.port());
    }
    private List<LogEntry> logs() {
        return Collections.nCopies(24, new LogEntry("2026-12-07 10:00:00", "ip", "admin", "FAILED"));
    }
    private List<DistributedTask> tasks(List<LogEntry> logs, ProcessingMode mode) {
        return TaskPartitioner.partition(logs, 4, mode, 2, 2, 5);
    }
    private DistributedScheduler scheduler(List<WorkerEndpoint> endpoints, int maxAttempts) {
        return new DistributedScheduler(new WorkerRegistry(endpoints), new WorkerClient(1000, 3000, 6000),
                3, new RetryPolicy(maxAttempts, 0));
    }
    private void verify(ScheduleResult result, List<LogEntry> logs) {
        PartialStatistics total = PartialStatistics.empty();
        for (var response : result.responses()) total = total.merge(response.statistics());
        assertEquals(PartialStatistics.fromAnalysisResult(new SequentialAnalyzer(5).analyze(logs, 0)), total);
        assertEquals(0L, result.duplicateResponses());
    }
    @Test void realWorkersHandleAllModes() throws Exception {
        try (var a = server("a",4); var b = server("b",4)) {
            a.start(); b.start();
            var scheduler = scheduler(List.of(endpoint(a),endpoint(b)), 2);
            for (ProcessingMode mode : ProcessingMode.values()) {
                var logs = logs(); var result = scheduler.schedule(tasks(logs,mode), logs.size());
                verify(result, logs);
                assertEquals(2, result.successfulWorkers().size());
                assertEquals(0L, result.failedAttempts());
            }
        }
    }
    @Test void realStoppedWorkerIsReassigned() throws Exception {
        try (var a = server("a",4); var b = server("b",4)) {
            a.start(); b.start();
            var endpoints = List.of(endpoint(a),endpoint(b));
            a.close();
            assertTrue(a.isTerminated());
            var logs = logs();
            var result = scheduler(endpoints,2).schedule(tasks(logs, ProcessingMode.FORK_JOIN), logs.size());
            verify(result, logs);
            assertEquals(3L, result.reassignments());
            assertEquals(3L, result.failedAttempts());
            assertEquals(java.util.Set.of("b"), result.successfulWorkers());
        }
    }
    @Test void realWorkerLimitFailureReassignsTask() throws Exception {
        try (var a = server("a",1); var b = server("b",4)) {
            a.start(); b.start();
            var logs = logs();
            var result = scheduler(List.of(endpoint(a),endpoint(b)), 2)
                    .schedule(tasks(logs, ProcessingMode.FORK_JOIN), logs.size());
            verify(result, logs);
            assertEquals(3L, result.attempts().stream()
                    .filter(t -> t.outcome() == TaskAttempt.Outcome.REMOTE_FAILURE).count());
        }
    }
    @Test void allRealWorkersStoppedCausesExplicitFailure() throws Exception {
        try (var a = server("a",4); var b = server("b",4)) {
            a.start(); b.start();
            var endpoints = List.of(endpoint(a),endpoint(b));
            a.close(); b.close();
            var input = tasks(logs(), ProcessingMode.SEQUENTIAL);
            var failure = assertThrows(TaskExecutionException.class,
                    () -> scheduler(endpoints,2).schedule(input,24));
            assertEquals(2, failure.attempts().size());
            assertTrue(failure.attempts().stream().allMatch(t -> t.outcome() == TaskAttempt.Outcome.IO_ERROR));
        }
    }
    @Test void droppedConnectionAfterReceivingTaskIsRetried() throws Exception {
        try (var listener = new java.net.ServerSocket(0, 1,
                     InetAddress.getByAddress(new byte[]{127,0,0,1}));
             var b = server("b",4)) {
            listener.setSoTimeout(5000);
            b.start();
            var pool = java.util.concurrent.Executors.newSingleThreadExecutor();
            try {
                var received = pool.submit(() -> {
                    try (var socket = listener.accept()) {
                        socket.setSoTimeout(3000);
                        return com.dsla.distributed.protocol.MessageCodec.readTask(socket.getInputStream());
                    }
                });
                var logs = logs().subList(0,4);
                var input = tasks(logs, ProcessingMode.FORK_JOIN);
                var result = scheduler(List.of(new WorkerEndpoint("a", "127.0.0.1",
                        listener.getLocalPort()), endpoint(b)), 2).schedule(input, logs.size());
                assertEquals(input.get(0).taskId(), received.get(5, java.util.concurrent.TimeUnit.SECONDS).taskId());
                assertEquals(1L, result.failedAttempts());
                assertEquals(1L, result.reassignments());
                verify(result, logs);
            } finally {
                pool.shutdownNow();
                assertTrue(pool.awaitTermination(6, java.util.concurrent.TimeUnit.SECONDS));
            }
        }
    }
}
