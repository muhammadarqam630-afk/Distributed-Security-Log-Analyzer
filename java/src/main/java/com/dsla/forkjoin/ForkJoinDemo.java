
package com.dsla.forkjoin;

import com.dsla.model.LogEntry;
import com.dsla.model.AnalysisResult;
import com.dsla.reader.LogReader;
import com.dsla.sequential.SequentialAnalyzer;
import com.dsla.benchmark.ResultValidator;

import java.util.List;
import java.util.Locale;
import java.util.TreeMap;
import java.util.Arrays;

public final class ForkJoinDemo {

    private ForkJoinDemo() {
    }

    public static void main(String[] args)
            throws Exception {

        String dataset = args.length > 0
                ? args[0]
                : "datasets/sample/auth_sample.csv";

        int parallelism = args.length > 1
                ? Integer.parseInt(args[1])
                : 4;

        int threshold = args.length > 2
                ? Integer.parseInt(args[2])
                : 16;

        int failureThreshold = args.length > 3
                ? Integer.parseInt(args[3])
                : 5;

        ForkJoinConfiguration configuration =
                new ForkJoinConfiguration(
                        parallelism,
                        threshold,
                        failureThreshold
                );

        ForkJoinAnalyzer analyzer =
                new ForkJoinAnalyzer(configuration);

        long readStart = System.nanoTime();

        LogReader reader = new LogReader();

        List<LogEntry> logs =
                reader.readLogs(dataset);

        long readNanos =
                System.nanoTime() - readStart;

        int readerInvalid =
                reader.getInvalidRecords();

        long sequentialStart =
                System.nanoTime();

        AnalysisResult sequential =
                new SequentialAnalyzer(
                        failureThreshold
                ).analyze(
                        logs,
                        readerInvalid
                );

        long sequentialNanos =
                System.nanoTime() - sequentialStart;

        ForkJoinExecutionResult execution =
                analyzer.execute(
                        logs,
                        readerInvalid
                );

        var partial =
                execution.partialResult();

        var statistics =
                execution.taskStatistics();

        var security =
                execution.securityResult();

        var pool =
                execution.poolExecution();

        var snapshot =
                pool.finalSnapshot();

        long actionStart =
                System.nanoTime();

        var action =
                analyzer.classifyWithStatistics(logs);

        long actionNanos =
                System.nanoTime() - actionStart;

        int[] classifications =
                action.classifications();

        int classifiedSuccess = 0;
        int classifiedFailed = 0;
        int classifiedInvalid = 0;

        boolean classificationMatch =
                classifications.length == logs.size();

        for (int i = 0;
             i < classifications.length;
             i++) {

            int value = classifications[i];

            switch (value) {

                case 1 -> classifiedSuccess++;

                case -1 -> classifiedFailed++;

                case 0 -> classifiedInvalid++;

                default -> classificationMatch = false;
            }

            if (value !=
                    LogClassificationAction.classifyRecord(
                            logs.get(i)
                    )) {

                classificationMatch = false;
            }
        }

        classificationMatch =
                classificationMatch

                && classifiedSuccess
                   == partial.successfulLogins()

                && classifiedFailed
                   == partial.failedLogins()

                && classifiedInvalid
                   == partial.invalidLogs();

        var differences =
                new ResultValidator().compare(
                        sequential,
                        security
                );

        boolean securityMatch =
                differences.isEmpty();

        boolean statisticsMatch =
                partial.totalLogs() == logs.size()

                && partial.successfulLogins()
                   == sequential.getSuccessfulLogins()

                && partial.failedLogins()
                   == sequential.getFailedLogins()

                && execution.totalInvalidRecords()
                   == sequential.getInvalidLogs()

                && partial.failuresByIp().equals(
                        sequential.getFailuresByIp()
                )

                && partial.failuresByUsername().equals(
                        sequential.getFailuresByUsername()
                );

        boolean treeValid =
                statistics.isConsistent()

                && statistics.totalTasks()
                   == 2 * statistics.leafTasks() - 1

                && statistics.processedRecords()
                   == logs.size()

                && statistics.maximumLeafSize()
                   <= threshold;

        boolean actionTreeValid =
                action.taskStatistics().isConsistent()

                && action.taskStatistics().processedRecords()
                   == logs.size()

                && action.taskStatistics().maximumLeafSize()
                   <= threshold;

        boolean poolsTerminated =
                execution.poolTerminated()

                && action.poolExecution()
                         .poolTerminated();

        System.out.println(
                "========================================"
        );

        System.out.println(
                " DSLA - PHASE 5 FORK/JOIN DEMO"
        );

        System.out.println(
                "========================================"
        );

        System.out.println("Dataset: " + dataset);

        System.out.println(
                "Parallelism: " + parallelism
        );

        System.out.println(
                "Task threshold: " + threshold
        );

        System.out.println(
                "Failure threshold: " + failureThreshold
        );

        System.out.println(
                "\n===== RECURSIVE TASK STATISTICS ====="
        );

        System.out.println(
                "Total tasks: " + statistics.totalTasks()
        );

        System.out.println(
                "Leaf tasks: " + statistics.leafTasks()
        );

        System.out.println(
                "Split tasks: " + statistics.splitTasks()
        );

        System.out.println(
                "Maximum recursion depth: "
                        + statistics.maximumDepth()
        );

        System.out.println(
                "Processed records: "
                        + statistics.processedRecords()
        );

        System.out.println(
                "Minimum leaf size: "
                        + statistics.minimumLeafSize()
        );

        System.out.println(
                "Maximum leaf size: "
                        + statistics.maximumLeafSize()
        );

        System.out.printf(
                Locale.ROOT,
                "Average leaf size: %.2f%n",
                statistics.averageLeafSize()
        );

        System.out.println(
                "\n===== WORKER LOAD DISTRIBUTION ====="
        );

        System.out.println(
                "Participating workers: "
                        + execution.participatingWorkers()
        );

        System.out.println(
                "Records by worker: "
                        + new TreeMap<>(
                                statistics.recordsByWorker()
                        )
        );

        System.out.println(
                "Leaves by worker: "
                        + new TreeMap<>(
                                statistics.leavesByWorker()
                        )
        );

        System.out.println(
                "\n===== POOL MONITORING ====="
        );

        System.out.println(
                "Pool size at snapshot: "
                        + snapshot.poolSize()
        );

        System.out.println(
                "Active threads at snapshot: "
                        + snapshot.activeThreads()
        );

        System.out.println(
                "Running threads at snapshot: "
                        + snapshot.runningThreads()
        );

        System.out.println(
                "Queued tasks at snapshot: "
                        + snapshot.queuedTasks()
        );

        System.out.println(
                "Queued submissions at snapshot: "
                        + snapshot.queuedSubmissions()
        );

        System.out.println(
                "Estimated steal count: "
                        + execution.estimatedStealCount()
        );

        System.out.println(
                "Monitoring samples: "
                        + pool.monitoringSamples().size()
        );

        for (var sample : pool.monitoringSamples()) {

            System.out.println(
                    "Pool sample: " + sample
            );
        }

        System.out.println(
                "\n===== MERGED SECURITY STATISTICS ====="
        );

        System.out.println(
                "Input list records: " + logs.size()
        );

        System.out.println(
                "Total records: " + security.getTotalLogs()
        );

        System.out.println(
                "Successful logins: "
                        + security.getSuccessfulLogins()
        );

        System.out.println(
                "Failed logins: "
                        + security.getFailedLogins()
        );

        System.out.println(
                "Reader invalid records: "
                        + readerInvalid
        );

        System.out.println(
                "Analysis invalid records: "
                        + partial.invalidLogs()
        );

        System.out.println(
                "Total invalid records: "
                        + execution.totalInvalidRecords()
        );

        System.out.println(
                "Failures by IP: "
                        + new TreeMap<>(
                                partial.failuresByIp()
                        )
        );

        System.out.println(
                "Failures by username: "
                        + new TreeMap<>(
                                partial.failuresByUsername()
                        )
        );

        System.out.println(
                "\n===== RECURSIVE ACTION ====="
        );

        System.out.println(
                "Classified successful: "
                        + classifiedSuccess
        );

        System.out.println(
                "Classified failed: "
                        + classifiedFailed
        );

        System.out.println(
                "Classified invalid: "
                        + classifiedInvalid
        );

        System.out.println(
                "Classification tasks: "
                        + action.taskStatistics().totalTasks()
        );

        System.out.println(
                "Classification depth: "
                        + action.taskStatistics().maximumDepth()
        );

        if (classifications.length <= 128) {

            System.out.println(
                    "Classification array: "
                            + Arrays.toString(classifications)
            );
        }

        System.out.println(
                "\n===== GLOBAL THREAT DETECTION ====="
        );

        System.out.println(
                "Suspicious IPs: "
                        + security.getSuspiciousIps()
        );

        System.out.println(
                "Suspicious usernames: "
                        + security.getSuspiciousUsernames()
        );

        System.out.println(
                "Structured alert count: "
                        + security.getAlerts().size()
        );

        System.out.println(
                "\n===== CORRECTNESS VALIDATION ====="
        );

        System.out.println(
                "Statistics match sequential: "
                        + statisticsMatch
        );

        System.out.println(
                "Complete security results match: "
                        + securityMatch
        );

        System.out.println(
                "RecursiveAction classification match: "
                        + classificationMatch
        );

        System.out.println(
                "Task tree valid: " + treeValid
        );

        System.out.println(
                "Action tree valid: "
                        + actionTreeValid
        );

        System.out.println(
                "Both pools terminated: "
                        + poolsTerminated
        );

        if (!differences.isEmpty()) {

            System.out.println(
                    "Security differences: "
                            + differences
            );
        }

        System.out.println(
                "\n===== PERFORMANCE ====="
        );

        printTime(
                "CSV reading",
                readNanos
        );

        printTime(
                "Sequential analysis",
                sequentialNanos
        );

        printTime(
                "RecursiveTask execution",
                pool.elapsedNanos()
        );

        printTime(
                "Global detection",
                execution.globalDetectionNanos()
        );

        printTime(
                "Total ForkJoin pipeline",
                execution.totalExecutionNanos()
        );

        printTime(
                "RecursiveAction classification",
                actionNanos
        );

        double speedup =
                execution.totalExecutionNanos() == 0
                        ? 0
                        : (double) sequentialNanos
                          / execution.totalExecutionNanos();

        double efficiency =
                speedup / parallelism * 100;

        System.out.printf(
                Locale.ROOT,
                "Observed speedup: %.4f%n",
                speedup
        );

        System.out.printf(
                Locale.ROOT,
                "Worker-normalized efficiency: %.2f%%%n",
                efficiency
        );

        System.out.println(
                "Timing note: single-run measurements "
                        + "include monitoring and pool lifecycle."
        );

        if (!statisticsMatch
                || !securityMatch
                || !classificationMatch
                || !treeValid
                || !actionTreeValid
                || !poolsTerminated) {

            throw new IllegalStateException(
                    "Phase 5 correctness validation failed"
            );
        }

        System.out.println(
                "Phase 5 demonstration completed."
        );
    }

    private static void printTime(
            String label,
            long nanos) {

        System.out.printf(
                Locale.ROOT,
                "%s: %.4f ms%n",
                label,
                nanos / 1_000_000.0
        );
    }
}
