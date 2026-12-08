package com.dsla.distributed.analysis;

import com.dsla.benchmark.ResultValidator;
import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.PartialStatistics;
import com.dsla.distributed.model.ProcessingMode;
import com.dsla.distributed.model.TaskResponse;
import com.dsla.distributed.scheduler.TaskPartitioner;
import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;
import com.dsla.sequential.SequentialAnalyzer;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class DistributedResultAggregatorTest {
    private final DistributedResultAggregator aggregator = new DistributedResultAggregator();
    private static LogEntry failed(String time, String ip, String user) {
        return new LogEntry("2026-12-07 " + time, ip, user, "FAILED");
    }
    private static List<LogEntry> burst() {
        return List.of(failed("10:01:00", "ip", "admin"), failed("10:00:00", "ip", "admin"),
                failed("10:00:30", "ip", "admin"), failed("10:00:15", "ip", "admin"),
                failed("10:00:45", "ip", "admin"));
    }
    private static List<DistributedTask> tasks(List<LogEntry> logs, int size, int threshold) {
        return TaskPartitioner.partition(logs, size, ProcessingMode.SEQUENTIAL, 1, 16, threshold);
    }
    private static TaskResponse response(DistributedTask task) {
        var logs = task.records().stream().map(r -> r.toLogEntry()).toList();
        return TaskResponse.success(task, "test-worker", PartialStatistics.fromAnalysisResult(
                new SequentialAnalyzer(task.failureThreshold()).analyze(logs, 0)), 10);
    }
    private static List<TaskResponse> responses(List<DistributedTask> tasks) {
        return tasks.stream().map(DistributedResultAggregatorTest::response).toList();
    }
    private AnalysisResult verify(List<LogEntry> logs, int size, int readerInvalid, int threshold)
            throws Exception {
        var tasks = tasks(logs, size, threshold);
        var actual = aggregator.aggregate(tasks, responses(tasks), logs.size(), readerInvalid, threshold);
        new ResultValidator().requireMatch(new SequentialAnalyzer(threshold).analyze(logs, readerInvalid),
                actual.securityResult());
        assertEquals(logs.size(), actual.mergedStatistics().totalLogs());
        assertTrue(actual.mergeNanos() >= 0);
        assertTrue(actual.globalDetectionNanos() >= 0);
        return actual.securityResult();
    }
    @Test void mergesCountsAndFailureMaps() throws Exception {
        var logs = new ArrayList<>(burst());
        logs.add(new LogEntry("2026-12-07 10:00:00", "other", "user", "SUCCESS"));
        var result = verify(logs, 2, 0, 5);
        assertEquals(6, result.getTotalLogs());
        assertEquals(1, result.getSuccessfulLogins());
        assertEquals(Map.of("ip", 5), result.getFailuresByIp());
    }
    @Test void detectsUnsortedBurstAcrossPartitionsAtInclusiveSixtySecondBoundary() throws Exception {
        var result = verify(burst(), 2, 0, 5);
        assertTrue(result.getAlerts().stream().anyMatch(a -> a.getRule().equals("BRUTE_FORCE_BURST")
                && a.getTarget().equals("ip | admin") && a.getFailedAttempts() == 5));
    }
    @Test void excludesBurstOutsideSixtySecondBoundary() throws Exception {
        var logs = new ArrayList<>(burst());
        logs.set(0, failed("10:01:01", "ip", "admin"));
        var result = verify(logs, 2, 0, 5);
        assertFalse(result.getAlerts().stream().anyMatch(a -> a.getRule().equals("BRUTE_FORCE_BURST")));
        assertEquals(2, result.getTotalAlerts());
    }
    @Test void detectsTargetedAccountAcrossDifferentIps() throws Exception {
        var logs = new ArrayList<LogEntry>();
        for (int i = 0; i < 5; i++) logs.add(failed("10:00:00", "ip" + i, "admin"));
        var result = verify(logs, 1, 0, 5);
        assertEquals(Map.of("admin", 5), result.getSuspiciousUsernames());
        assertTrue(result.getSuspiciousIps().isEmpty());
    }
    @Test void detectsPasswordSprayingAcrossAccounts() throws Exception {
        var logs = new ArrayList<LogEntry>();
        for (int i = 0; i < 5; i++) logs.add(failed("10:00:00", "ip", "user" + i));
        var result = verify(logs, 1, 0, 5);
        assertEquals(Map.of("ip", 5), result.getSuspiciousIps());
        assertTrue(result.getSuspiciousUsernames().isEmpty());
    }
    @Test void legitimateIdenticalInputRowsAreNotDeduplicated() throws Exception {
        var result = verify(Collections.nCopies(5, failed("10:00:00", "ip", "admin")), 1, 0, 5);
        assertEquals(5, result.getFailedLogins());
        assertEquals(3, result.getTotalAlerts());
    }
    @Test void countsReaderRejectedAndInMemoryInvalidRecordsExactlyOnce() throws Exception {
        var logs = new ArrayList<LogEntry>();
        logs.add(null);
        logs.add(new LogEntry("bad-date", "ip", "user", "FAILED"));
        logs.add(new LogEntry("2026-02-30 10:00:00", "ip", "user", "FAILED"));
        logs.add(new LogEntry("2026-12-07 10:00:00", " ", "user", "FAILED"));
        logs.add(new LogEntry("2026-12-07 10:00:00", "ip", null, "FAILED"));
        logs.add(new LogEntry("2026-12-07 10:00:00", "ip", "user", "UNKNOWN"));
        logs.add(new LogEntry("2026-12-07 10:00:00", "ip", "user", "failed"));
        var result = verify(logs, 2, 3, 5);
        assertEquals(10, result.getTotalLogs());
        assertEquals(9, result.getInvalidLogs());
        assertEquals(1, result.getFailedLogins());
    }
    @Test void handlesEmptyDatasetAndReaderOnlyInvalidRows() throws Exception {
        assertEquals(0, verify(List.of(), 2, 0, 5).getTotalLogs());
        assertEquals(4, verify(List.of(), 2, 4, 5).getInvalidLogs());
    }
    @Test void supportsCustomFailureThreshold() throws Exception {
        assertEquals(3, verify(burst().subList(0, 3), 1, 0, 3).getTotalAlerts());
    }
    @Test void rejectsMissingResponses() {
        var tasks = tasks(burst(), 2, 5);
        assertThrows(IllegalArgumentException.class, () -> aggregator.aggregate(tasks,
                responses(tasks).subList(0, 2), 5, 0, 5));
    }
    @Test void rejectsDuplicateResponsesEvenWithMatchingListLength() {
        var tasks = tasks(burst(), 2, 5);
        var responses = new ArrayList<>(responses(tasks));
        responses.set(1, responses.get(0));
        assertThrows(IllegalArgumentException.class, () -> aggregator.aggregate(tasks, responses, 5, 0, 5));
    }
    @Test void rejectsOutOfOrderResponses() {
        var tasks = tasks(burst(), 2, 5);
        var responses = new ArrayList<>(responses(tasks));
        Collections.swap(responses, 0, 1);
        assertThrows(IllegalArgumentException.class, () -> aggregator.aggregate(tasks, responses, 5, 0, 5));
    }
    @Test void rejectsUnexpectedTaskIdentity() {
        var tasks = tasks(burst(), 2, 5);
        var responses = new ArrayList<>(responses(tasks));
        responses.set(0, response(tasks(burst(), 2, 5).get(0)));
        assertThrows(IllegalArgumentException.class, () -> aggregator.aggregate(tasks, responses, 5, 0, 5));
    }
    @Test void rejectsFailedWorkerResponse() {
        var tasks = tasks(burst(), 2, 5);
        var responses = new ArrayList<>(responses(tasks));
        responses.set(0, TaskResponse.failure(tasks.get(0), "test-worker", "rejected", 10));
        assertThrows(IllegalArgumentException.class, () -> aggregator.aggregate(tasks, responses, 5, 0, 5));
    }
    @Test void rejectsInconsistentRemoteFailureMaps() {
        var tasks = tasks(burst(), 2, 5);
        var responses = new ArrayList<>(responses(tasks));
        responses.set(0, TaskResponse.success(tasks.get(0), "test-worker",
                new PartialStatistics(2, 0, 2, 0, Map.of("different-ip", 2), Map.of("admin", 2)), 10));
        assertThrows(IllegalStateException.class, () -> aggregator.aggregate(tasks, responses, 5, 0, 5));
    }
    @Test void rejectsIncompleteTaskCoverageAndThresholdMismatch() {
        var tasks = tasks(burst(), 2, 5);
        assertThrows(IllegalArgumentException.class, () -> aggregator.aggregate(tasks, responses(tasks), 6, 0, 5));
        assertThrows(IllegalArgumentException.class, () -> aggregator.aggregate(tasks, responses(tasks), 5, 0, 3));
    }
    @Test void rejectsInvalidCountsAndOverflow() {
        var tasks = tasks(burst(), 2, 5);
        assertThrows(IllegalArgumentException.class, () -> aggregator.aggregate(tasks, responses(tasks), 5, -1, 5));
        assertThrows(ArithmeticException.class, () -> aggregator.aggregate(tasks, responses(tasks), 5, Integer.MAX_VALUE, 5));
    }
    @Test void respectsCallerInterruption() {
        Thread.currentThread().interrupt();
        try {
            assertThrows(InterruptedException.class, () -> aggregator.aggregate(List.of(), List.of(), 0, 0, 5));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
    }
}
