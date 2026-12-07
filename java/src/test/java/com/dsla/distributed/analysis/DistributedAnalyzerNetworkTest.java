package com.dsla.distributed.analysis;

import com.dsla.benchmark.ResultValidator;
import com.dsla.distributed.coordinator.WorkerRegistry;
import com.dsla.distributed.model.ProcessingMode;
import com.dsla.distributed.model.WorkerEndpoint;
import com.dsla.distributed.scheduler.RetryPolicy;
import com.dsla.distributed.scheduler.TaskAttempt;
import com.dsla.distributed.scheduler.TaskExecutionException;
import com.dsla.distributed.worker.WorkerServer;
import com.dsla.model.LogEntry;
import com.dsla.sequential.SequentialAnalyzer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(60)
class DistributedAnalyzerNetworkTest {
    private WorkerServer server(String id, int limit) throws Exception {
        return new WorkerServer(id, InetAddress.getByAddress(new byte[]{127,0,0,1}), 0,
                2, 8, limit, 5000, 15000, 1000);
    }
    private WorkerEndpoint endpoint(WorkerServer server) {
        return new WorkerEndpoint(server.workerId(), "127.0.0.1", server.port());
    }
    private DistributedAnalyzer analyzer(List<WorkerEndpoint> endpoints, ProcessingMode mode, int size, int threshold) {
        return new DistributedAnalyzer(new DistributedConfiguration(size, mode,
                mode == ProcessingMode.SEQUENTIAL ? 1 : 2, 2, threshold, 3,
                new RetryPolicy(3, 0), 1000, 5000, 10000), new WorkerRegistry(endpoints));
    }
    private LogEntry failed(String time, String ip, String username) {
        return new LogEntry("2026-12-07 " + time, ip, username, "FAILED");
    }
    private List<LogEntry> attacks() {
        var logs = new ArrayList<LogEntry>();
        // Round-robin one-record tasks spread each attack across workers.
        for (int i = 0; i < 5; i++) {
            logs.add(failed("10:00:0" + i, "burst-ip", "burst-user"));
            logs.add(failed("10:01:0" + i, "distributed-" + i, "target-account"));
            logs.add(failed("10:02:0" + i, "spray-ip", "spray-user-" + i));
        }
        // Keep the five events of each attack from landing only on one worker.
        Collections.rotate(logs.subList(3, 6), 1);
        Collections.rotate(logs.subList(6, 9), 2);
        return logs;
    }
    private void equivalent(List<LogEntry> logs, int readerInvalid, int threshold, DistributedExecutionResult actual) {
        new ResultValidator().requireMatch(new SequentialAnalyzer(threshold).analyze(logs, readerInvalid), actual.securityResult());
        assertEquals(logs.size(), actual.inputRecords());
        assertEquals((long) actual.taskCount(), actual.schedule().responses().stream().map(r -> r.taskId()).distinct().count());
    }
    @Test void threeRealWorkersDetectCrossWorkerAttacksInAllModes() throws Exception {
        try (var a = server("a",4); var b = server("b",4); var c = server("c",4)) {
            a.start(); b.start(); c.start();
            var endpoints = List.of(endpoint(a),endpoint(b),endpoint(c));
            var logs = attacks();
            for (ProcessingMode mode : ProcessingMode.values()) {
                var result = analyzer(endpoints, mode, 1, 5).execute(logs);
                equivalent(logs, 0, 5, result);
                assertEquals(3, result.schedule().successfulWorkers().size());
                assertEquals(0L, result.schedule().failedAttempts());
                assertEquals(5, result.securityResult().getTotalAlerts());
                var burstWorkers = new java.util.HashSet<String>();
                for (int i = 0; i < logs.size(); i++) {
                    if (logs.get(i).getIpAddress().equals("burst-ip")) {
                        burstWorkers.add(result.schedule().responses().get(i).workerId());
                    }
                }
                assertTrue(burstWorkers.size() > 1);
            }
        }
    }
    @Test void malformedAndIdenticalRowsRemainEquivalentInAllModes() throws Exception {
        try (var a = server("a",4); var b = server("b",4)) {
            a.start(); b.start();
            var logs = new ArrayList<>(Collections.nCopies(5, failed("10:00:00", "ip", "user")));
            logs.add(null);
            logs.add(new LogEntry("bad-date", "ip", "user", "FAILED"));
            logs.add(new LogEntry("2026-12-07 10:00:00", "ip", "user", "UNKNOWN"));
            for (ProcessingMode mode : ProcessingMode.values()) {
                var result = analyzer(List.of(endpoint(a),endpoint(b)), mode, 2, 5).execute(logs, 2);
                equivalent(logs, 2, 5, result);
                assertEquals(5, result.securityResult().getInvalidLogs());
                assertEquals(5, result.securityResult().getFailedLogins());
            }
        }
    }
    @Test void stoppedWorkerRecoveryPreservesFullSecurityResult() throws Exception {
        try (var a = server("a",4); var b = server("b",4)) {
            a.start(); b.start();
            var endpoints = List.of(endpoint(a),endpoint(b));
            a.close();
            var logs = attacks();
            var result = analyzer(endpoints, ProcessingMode.FORK_JOIN, 2, 5).execute(logs);
            equivalent(logs, 0, 5, result);
            assertTrue(result.schedule().reassignments() > 0);
            assertTrue(result.schedule().attempts().stream().anyMatch(t -> t.outcome() == TaskAttempt.Outcome.IO_ERROR));
            assertEquals(java.util.Set.of("b"), result.schedule().successfulWorkers());
        }
    }
    @Test void remoteProcessingRejectionPreservesFullSecurityResult() throws Exception {
        try (var a = server("a",1); var b = server("b",4)) {
            a.start(); b.start();
            var logs = attacks();
            var result = analyzer(List.of(endpoint(a),endpoint(b)), ProcessingMode.FORK_JOIN, 2, 5).execute(logs);
            equivalent(logs, 0, 5, result);
            assertTrue(result.schedule().attempts().stream().anyMatch(t -> t.outcome() == TaskAttempt.Outcome.REMOTE_FAILURE));
            assertTrue(result.schedule().retryAttempts() > 0);
        }
    }
    @Test void noWorkerAvailableProducesExplicitFailure() throws Exception {
        try (var a = server("a",4)) {
            a.start();
            var endpoint = endpoint(a);
            a.close();
            var analysis = analyzer(List.of(endpoint), ProcessingMode.SEQUENTIAL, 2, 5);
            var failure = assertThrows(TaskExecutionException.class, () -> analysis.execute(attacks()));
            assertEquals(3, failure.attempts().size());
        }
    }
    @Test void customThresholdAndUnevenPartitionsRemainEquivalent() throws Exception {
        try (var a = server("a",4); var b = server("b",4)) {
            a.start(); b.start();
            var logs = attacks();
            var result = analyzer(List.of(endpoint(a),endpoint(b)), ProcessingMode.FORK_JOIN, 4, 3).execute(logs);
            equivalent(logs, 0, 3, result);
            assertEquals(4, result.taskCount());
        }
    }
}
