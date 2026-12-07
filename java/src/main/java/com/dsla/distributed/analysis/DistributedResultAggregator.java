package com.dsla.distributed.analysis;

import com.dsla.detection.ThreatDetector;
import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.PartialStatistics;
import com.dsla.distributed.model.TaskResponse;
import com.dsla.distributed.scheduler.TaskPartitioner;
import com.dsla.model.AnalysisResult;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Reduces accepted remote statistics; reuses the existing global threat rules. */
public final class DistributedResultAggregator {
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter
            .ofPattern("uuuu-MM-dd HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);

    public record Aggregation(AnalysisResult securityResult, PartialStatistics mergedStatistics,
                              long mergeNanos, long globalDetectionNanos) {
        public Aggregation {
            Objects.requireNonNull(securityResult);
            Objects.requireNonNull(mergedStatistics);
            if (mergeNanos < 0 || globalDetectionNanos < 0) {
                throw new IllegalArgumentException("Negative aggregation duration");
            }
        }
    }

    /** Responses must come from a successful scheduler run, in original task order. */
    public Aggregation aggregate(List<DistributedTask> inputTasks, List<TaskResponse> inputResponses,
                                 int expectedRecords, int readerInvalidRecords, int failureThreshold)
            throws InterruptedException {
        checkInterrupted();
        if (readerInvalidRecords < 0 || expectedRecords < 0 || failureThreshold < 1) {
            throw new IllegalArgumentException("Invalid aggregation configuration");
        }
        int total = Math.addExact(expectedRecords, readerInvalidRecords);
        long mergeStarted = System.nanoTime();
        List<DistributedTask> tasks = List.copyOf(inputTasks);
        List<TaskResponse> responses = List.copyOf(inputResponses);
        TaskPartitioner.verifyCoverage(tasks, expectedRecords);
        if (tasks.size() != responses.size()) {
            throw new IllegalArgumentException("Response count does not match task count");
        }
        int mergedTotal = 0;
        int successful = 0;
        int failed = 0;
        int invalid = 0;
        Map<String, Integer> ipFailures = new HashMap<>();
        Map<String, Integer> userFailures = new HashMap<>();
        for (int i = 0; i < tasks.size(); i++) {
            checkInterrupted();
            DistributedTask task = tasks.get(i);
            TaskResponse response = responses.get(i);
            if (task.recordCount() < 1 || task.failureThreshold() != failureThreshold
                    || !response.matchesTask(task) || !response.successful()
                    || response.statistics() == null
                    || response.statistics().totalLogs() != task.recordCount()) {
                throw new IllegalArgumentException("Unacceptable ordered response at task " + i);
            }
            PartialStatistics partial = response.statistics();
            mergedTotal = Math.addExact(mergedTotal, partial.totalLogs());
            successful = Math.addExact(successful, partial.successfulLogins());
            failed = Math.addExact(failed, partial.failedLogins());
            invalid = Math.addExact(invalid, partial.invalidLogs());
            partial.failuresByIp().forEach((key, value) -> ipFailures.merge(key, value, Math::addExact));
            partial.failuresByUsername().forEach((key, value) -> userFailures.merge(key, value, Math::addExact));
        }
        PartialStatistics merged = new PartialStatistics(mergedTotal, successful, failed, invalid,
                ipFailures, userFailures);
        if (merged.totalLogs() != expectedRecords) {
            throw new IllegalStateException("Merged records do not cover input");
        }
        long mergeNanos = elapsed(mergeStarted);
        long detectionStarted = System.nanoTime();

        // Version 1 returns failure counts, not timestamp history. Replay only
        // candidate failed events from the immutable original task records.
        // ThreatDetector performs its original field checks and sorts history.
        ThreatDetector detector = new ThreatDetector(failureThreshold);
        for (DistributedTask task : tasks) {
            for (var record : task.records()) {
                checkInterrupted();
                if (!record.present() || record.timestamp() == null || record.status() == null
                        || !"FAILED".equals(record.status().toUpperCase(Locale.ROOT))) {
                    continue;
                }
                try {
                    detector.processLog(LocalDateTime.parse(record.timestamp(), FORMATTER),
                            record.ipAddress(), record.username(), "FAILED");
                } catch (DateTimeParseException invalidTimestamp) {
                    // Original sequential semantics: malformed timestamps are not failed events.
                    // Their invalid-record count is already in the remote statistics.
                }
            }
        }
        AnalysisResult alerts = detector.finish();
        checkInterrupted();
        if (alerts.getFailedLogins() != merged.failedLogins()
                || !alerts.getFailuresByIp().equals(merged.failuresByIp())
                || !alerts.getFailuresByUsername().equals(merged.failuresByUsername())) {
            throw new IllegalStateException("Remote failure counts/maps differ from global failed-event history");
        }
        // Remote statistics supply the final counts/maps. Reader-invalid rows
        // are added only here, never transmitted or counted once per worker.
        AnalysisResult result = new AnalysisResult(total, merged.successfulLogins(), merged.failedLogins(),
                merged.failuresByIp(), merged.failuresByUsername(), Map.of(), Map.of());
        if (result.getInvalidLogs() != Math.addExact(merged.invalidLogs(), readerInvalidRecords)) {
            throw new IllegalStateException("Invalid record accounting mismatch");
        }
        for (var alert : alerts.getAlerts()) {
            checkInterrupted();
            result.addAlert(alert);
        }
        result.setExecutionMode("Distributed");
        long detectionNanos = elapsed(detectionStarted);
        result.setExecutionTimeNanos(Math.addExact(mergeNanos, detectionNanos));
        return new Aggregation(result, merged, mergeNanos, detectionNanos);
    }

    private static void checkInterrupted() throws InterruptedException {
        if (Thread.currentThread().isInterrupted()) {
            throw new InterruptedException("Distributed aggregation interrupted");
        }
    }
    private static long elapsed(long started) { return Math.max(0L, System.nanoTime() - started); }
}
