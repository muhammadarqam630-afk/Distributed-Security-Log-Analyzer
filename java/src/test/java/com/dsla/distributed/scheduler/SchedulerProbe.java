package com.dsla.distributed.scheduler;

import com.dsla.distributed.coordinator.WorkerClient;
import com.dsla.distributed.coordinator.WorkerRegistry;
import com.dsla.distributed.model.PartialStatistics;
import com.dsla.distributed.model.ProcessingMode;
import com.dsla.model.LogEntry;
import com.dsla.reader.LogReader;
import com.dsla.sequential.SequentialAnalyzer;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Independent-JVM correctness/fault-tolerance probe; not the final coordinator CLI. */
public final class SchedulerProbe {
    private SchedulerProbe() { }

    public static void main(String[] args) throws Exception {
        if (args.length != 5) {
            throw new IllegalArgumentException("Usage: SchedulerProbe <dataset> <registry> <mode> <size> <scenario>");
        }
        String scenario = args[4].toUpperCase(Locale.ROOT);
        if (!Set.of("HEALTHY", "OFFLINE", "REJECTED", "EXHAUSTED").contains(scenario)) {
            throw new IllegalArgumentException("Unknown scenario");
        }
        var registry = WorkerRegistry.parse(args[1]);
        var mode = ProcessingMode.valueOf(args[2].toUpperCase(Locale.ROOT));
        int size = Integer.parseInt(args[3]);
        int parallelism = mode == ProcessingMode.SEQUENTIAL ? 1 : 4;
        var reader = new LogReader();
        List<LogEntry> logs = reader.readLogs(args[0]);
        int readerInvalid = reader.getInvalidRecords();
        var tasks = TaskPartitioner.partition(logs, size, mode, parallelism, 16, 5);
        var scheduler = new DistributedScheduler(registry, new WorkerClient(2000, 15000, 30000),
                3, new RetryPolicy(3, 50));
        System.out.println("===== DSLA CONCURRENT SCHEDULER PROBE =====");
        System.out.println("Scenario: " + scenario);
        System.out.println("Mode: " + mode);
        System.out.println("Dataset: " + args[0]);
        System.out.println("Partition size: " + size);
        System.out.println("Configured workers: " + registry.size());
        System.out.println("Input list records: " + logs.size());
        System.out.println("Reader invalid records: " + readerInvalid);
        System.out.println("Generated tasks: " + tasks.size());
        System.out.println("Maximum attempts per task: 3");
        if (logs.isEmpty()) throw new IllegalArgumentException("Probe requires a nonempty dataset");
        ScheduleResult result;
        try {
            result = scheduler.schedule(tasks, logs.size());
        } catch (TaskExecutionException failure) {
            for (var attempt : failure.attempts()) printAttempt(attempt);
            System.out.println("Failed task UUID: " + failure.taskId());
            System.out.println("Exhausted attempts: " + failure.attempts().size());
            System.out.println("Successful schedule returned: false");
            if (!scenario.equals("EXHAUSTED") || failure.attempts().size() != 3
                    || failure.attempts().stream().anyMatch(a -> a.outcome() != TaskAttempt.Outcome.IO_ERROR)) {
                throw failure;
            }
            System.out.println("SCHEDULER EXHAUSTION PROBE PASSED");
            return;
        }
        if (scenario.equals("EXHAUSTED")) throw new IllegalStateException("Unexpected successful schedule");
        for (var attempt : result.attempts()) printAttempt(attempt);
        var combined = PartialStatistics.empty();
        Set<UUID> accepted = new HashSet<>();
        for (int i = 0; i < tasks.size(); i++) {
            var task = tasks.get(i);
            var response = result.responses().get(i);
            var expected = PartialStatistics.fromAnalysisResult(new SequentialAnalyzer(5)
                    .analyze(logs.subList(task.startIndex(), task.endExclusive()), 0));
            if (!response.matchesTask(task) || !response.successful() || !accepted.add(response.taskId())
                    || !expected.equals(response.statistics())) {
                throw new IllegalStateException("Partition validation failed");
            }
            combined = combined.merge(response.statistics());
        }
        if (result.responses().size() != tasks.size() || accepted.size() != tasks.size()
                || result.duplicateResponses() != 0 || !combined.matches(new SequentialAnalyzer(5)
                        .analyze(logs, readerInvalid), readerInvalid)) {
            throw new IllegalStateException("Combined validation failed");
        }
        if (scenario.equals("HEALTHY") && (result.failedAttempts() != 0
                || result.successfulWorkers().size() != Math.min(tasks.size(), registry.size()))) {
            throw new IllegalStateException("Unexpected failure or missing healthy worker");
        }
        if (scenario.equals("OFFLINE") || scenario.equals("REJECTED")) {
            var expectedOutcome = scenario.equals("OFFLINE") ? TaskAttempt.Outcome.IO_ERROR
                    : TaskAttempt.Outcome.REMOTE_FAILURE;
            if (result.reassignments() < 1 || result.retryAttempts() < 1
                    || result.attempts().stream().noneMatch(a -> a.workerId().equals(registry.get(0).workerId())
                            && a.outcome() == expectedOutcome)
                    || result.successfulWorkers().contains(registry.get(0).workerId())) {
                throw new IllegalStateException("Required failure/reassignment not observed");
            }
        }
        System.out.println("===== SCHEDULER VALIDATION =====");
        System.out.println("Accepted unique responses: " + accepted.size());
        System.out.println("Participating workers: " + result.successfulWorkers().size());
        System.out.println("Total attempts: " + result.attempts().size());
        System.out.println("Failed attempts: " + result.failedAttempts());
        System.out.println("Retry attempts: " + result.retryAttempts());
        System.out.println("Worker reassignments: " + result.reassignments());
        System.out.println("Duplicate accepted results: " + (result.responses().size() - accepted.size()));
        System.out.println("Ignored duplicate responses: " + result.duplicateResponses());
        System.out.println("Peak concurrent exchanges: " + result.peakConcurrentExchanges());
        System.out.println("Combined records: " + combined.totalLogs());
        System.out.println("Successful logins: " + combined.successfulLogins());
        System.out.println("Failed logins: " + combined.failedLogins());
        System.out.println("Total invalid records: " + Math.addExact(combined.invalidLogs(), readerInvalid));
        System.out.printf(Locale.ROOT, "Scheduler time: %.4f ms%n", result.elapsedMilliseconds());
        System.out.println("Complete task coverage: true");
        System.out.println("All partition statistics match: true");
        System.out.println("Combined statistics match sequential: true");
        System.out.println("SCHEDULER PROBE PASSED");
    }

    private static void printAttempt(TaskAttempt attempt) {
        System.out.printf(Locale.ROOT, "Task=%s Index=%d Attempt=%d Worker=%s Outcome=%s ExchangeMs=%.4f%n",
                attempt.taskId(), attempt.taskIndex(), attempt.attemptNumber(), attempt.workerId(),
                attempt.outcome(), attempt.elapsedMilliseconds());
    }
}
