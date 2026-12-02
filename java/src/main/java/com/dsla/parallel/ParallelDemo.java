
package com.dsla.parallel;

import com.dsla.model.LogEntry;
import com.dsla.model.AnalysisResult;
import com.dsla.reader.LogReader;
import com.dsla.sequential.SequentialAnalyzer;

import java.util.List;
import java.util.Locale;

public final class ParallelDemo {

    private ParallelDemo() {
    }

    public static void main(String[] args)
            throws Exception {

        String dataset = args.length > 0
                ? args[0]
                : "datasets/sample/auth_sample.csv";

        int threads = args.length > 1
                ? Integer.parseInt(args[1])
                : 4;

        MultithreadedAnalyzer.WorkerMode mode =
                args.length > 2
                        ? MultithreadedAnalyzer.WorkerMode
                        .valueOf(
                                args[2].toUpperCase(
                                        Locale.ROOT
                                )
                        )
                        : MultithreadedAnalyzer.WorkerMode
                        .RUNNABLE;

        List<LogEntry> logs =
                new LogReader().readLogs(dataset);

        MultithreadedAnalyzer parallel =
                new MultithreadedAnalyzer(
                        threads,
                        mode
                );

        long sequentialStart = System.nanoTime();

        AnalysisResult sequentialResult =
                new SequentialAnalyzer().analyze(logs);

        long sequentialTime =
                System.nanoTime() - sequentialStart;

        long parallelStart = System.nanoTime();

        List<PartialAnalysisResult> partials =
                parallel.analyzePartials(logs);

        long workerTime =
                System.nanoTime() - parallelStart;

        long mergeStart = System.nanoTime();

        ResultMerger.MergedStatistics merged =
                ResultMerger.mergeStatistics(partials);

        long mergeTime =
                System.nanoTime() - mergeStart;

        long finalizationStart = System.nanoTime();

        AnalysisResult parallelResult =
                new SequentialAnalyzer()
                        .analyze(merged.records());

        long finalizationTime =
                System.nanoTime() - finalizationStart;

        long parallelTime =
                System.nanoTime() - parallelStart;

        System.out.println(
                "========================================"
        );

        System.out.println(
                " DSLA - PHASE 3 MULTITHREADING DEMO"
        );

        System.out.println(
                "========================================"
        );

        System.out.println("Dataset: " + dataset);

        System.out.println("Worker mode: " + mode);

        System.out.println(
                "Requested threads: " + threads
        );

        int actualThreads =
                parallel.getActualThreadCount(
                        logs.size()
                );

        System.out.println(
                "Actual worker threads: " + actualThreads
        );

        System.out.println(
                "\n===== WORKER RESULTS ====="
        );

        for (PartialAnalysisResult partial : partials) {

            System.out.printf(
                    "Partition %d: total=%d, "
                            + "success=%d, failed=%d, other=%d%n",
                    partial.getPartitionId(),
                    partial.getTotalLogs(),
                    partial.getSuccessfulLogins(),
                    partial.getFailedLogins(),
                    partial.getOtherRecords()
            );
        }

        System.out.println(
                "\n===== MERGED WORKER STATISTICS ====="
        );

        System.out.println(
                "Total records: " + merged.totalLogs()
        );

        System.out.println(
                "Successful logins: "
                        + merged.successfulLogins()
        );

        System.out.println(
                "Failed logins: "
                        + merged.failedLogins()
        );

        System.out.println(
                "Other statuses: "
                        + merged.otherRecords()
        );

        System.out.println(
                "Failures by IP: "
                        + merged.failuresByIp()
        );

        System.out.println(
                "Failures by username: "
                        + merged.failuresByUsername()
        );

        System.out.println(
                "\n===== FINAL SECURITY RESULT ====="
        );

        System.out.println(
                "Total logs: "
                        + parallelResult.getTotalLogs()
        );

        System.out.println(
                "Successful logins: "
                        + parallelResult.getSuccessfulLogins()
        );

        System.out.println(
                "Failed logins: "
                        + parallelResult.getFailedLogins()
        );

        System.out.println(
                "Suspicious IPs: "
                        + parallelResult.getSuspiciousIps()
        );

        System.out.println(
                "Suspicious usernames: "
                        + parallelResult.getSuspiciousUsernames()
        );

        boolean matching =
                sequentialResult.getTotalLogs()
                        == parallelResult.getTotalLogs()

                && sequentialResult.getSuccessfulLogins()
                        == parallelResult.getSuccessfulLogins()

                && sequentialResult.getFailedLogins()
                        == parallelResult.getFailedLogins()

                && sequentialResult.getFailuresByIp()
                        .equals(
                                parallelResult.getFailuresByIp()
                        )

                && sequentialResult.getFailuresByUsername()
                        .equals(
                                parallelResult
                                        .getFailuresByUsername()
                        )

                && sequentialResult.getSuspiciousIps()
                        .equals(
                                parallelResult.getSuspiciousIps()
                        )

                && sequentialResult.getSuspiciousUsernames()
                        .equals(
                                parallelResult
                                        .getSuspiciousUsernames()
                        );

        System.out.println(
                "\nCore sequential/parallel results match: "
                        + matching
        );

        System.out.println(
                "\n===== PERFORMANCE ====="
        );

        System.out.printf(
                Locale.ROOT,
                "Sequential analysis: %.4f ms%n",
                sequentialTime / 1_000_000.0
        );

        System.out.printf(
                Locale.ROOT,
                "Partitioning and workers: %.4f ms%n",
                workerTime / 1_000_000.0
        );

        System.out.printf(
                Locale.ROOT,
                "Result merging: %.4f ms%n",
                mergeTime / 1_000_000.0
        );

        System.out.printf(
                Locale.ROOT,
                "Global detection: %.4f ms%n",
                finalizationTime / 1_000_000.0
        );

        System.out.printf(
                Locale.ROOT,
                "Total parallel pipeline: %.4f ms%n",
                parallelTime / 1_000_000.0
        );

        if (parallelTime > 0 && actualThreads > 0) {

            double speedup =
                    (double) sequentialTime / parallelTime;

            double efficiency =
                    speedup / actualThreads * 100;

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
        }

        System.out.println(
                "\nNote: single-run timing is illustrative."
        );

        if (!matching) {

            throw new IllegalStateException(
                    "Sequential and parallel results differ"
            );
        }

        System.out.println(
                "Phase 3 demonstration completed."
        );
    }
}
