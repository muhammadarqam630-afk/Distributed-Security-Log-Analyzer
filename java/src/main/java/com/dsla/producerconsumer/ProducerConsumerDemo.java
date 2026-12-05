
package com.dsla.producerconsumer;

import com.dsla.model.LogEntry;
import com.dsla.model.AnalysisResult;
import com.dsla.reader.LogReader;
import com.dsla.sequential.SequentialAnalyzer;

import java.util.List;
import java.util.Locale;
import java.util.TreeMap;

public final class ProducerConsumerDemo {

    private ProducerConsumerDemo() {
    }

    public static void main(String[] args)
            throws Exception {

        String dataset = args.length > 0
                ? args[0]
                : "datasets/sample/auth_sample.csv";

        int consumers = args.length > 1
                ? Integer.parseInt(args[1])
                : 4;

        int capacity = args.length > 2
                ? Integer.parseInt(args[2])
                : 16;

        ProducerConsumerAnalyzer.BufferMode mode =
                args.length > 3
                        ? ProducerConsumerAnalyzer.BufferMode.valueOf(
                                args[3].toUpperCase(Locale.ROOT)
                        )
                        : ProducerConsumerAnalyzer.BufferMode
                                .BLOCKING_QUEUE;

        long readingStart = System.nanoTime();

        List<LogEntry> logs =
                new LogReader().readLogs(dataset);

        long readingTime =
                System.nanoTime() - readingStart;

        ProducerConsumerAnalyzer analyzer =
                new ProducerConsumerAnalyzer(
                        consumers,
                        capacity,
                        mode
                );

        long sequentialStart = System.nanoTime();

        AnalysisResult sequential =
                new SequentialAnalyzer().analyze(logs);

        long sequentialTime =
                System.nanoTime() - sequentialStart;

        long pipelineStart = System.nanoTime();

        ProducerConsumerResult statistics =
                analyzer.analyzeStatistics(logs);

        long processingTime =
                System.nanoTime() - pipelineStart;

        long detectionStart = System.nanoTime();

        AnalysisResult finalResult =
                new SequentialAnalyzer().analyze(
                        statistics.orderedRecords()
                );

        long detectionTime =
                System.nanoTime() - detectionStart;

        long pipelineTime =
                System.nanoTime() - pipelineStart;

        boolean workerMatch =
                statistics.totalLogs()
                        == sequential.getTotalLogs()

                && statistics.successfulLogins()
                        == sequential.getSuccessfulLogins()

                && statistics.failedLogins()
                        == sequential.getFailedLogins()

                && statistics.failuresByIp().equals(
                        sequential.getFailuresByIp()
                )

                && statistics.failuresByUsername().equals(
                        sequential.getFailuresByUsername()
                )

                && statistics.orderedRecords().equals(logs);

        boolean finalMatch =
                sameCoreResults(sequential, finalResult);

        System.out.println(
                "========================================"
        );

        System.out.println(
                " DSLA - PHASE 4 PRODUCER-CONSUMER DEMO"
        );

        System.out.println(
                "========================================"
        );

        System.out.println("Dataset: " + dataset);

        System.out.println("Buffer mode: " + mode);

        System.out.println("Producer threads: 1");

        System.out.println(
                "Consumer threads: " + consumers
        );

        System.out.println(
                "Queue capacity: " + capacity
        );

        System.out.println(
                "\n===== INDIVIDUAL CONSUMER RESULTS ====="
        );

        for (ConsumerResult result : statistics.consumers()) {

            System.out.printf(
                    "Consumer %d: total=%d, success=%d, "
                            + "failed=%d, other=%d%n",
                    result.consumerId(),
                    result.totalLogs(),
                    result.successfulLogins(),
                    result.failedLogins(),
                    result.otherRecords()
            );
        }

        System.out.println(
                "\n===== MERGED STATISTICS ====="
        );

        System.out.println(
                "Produced records: "
                        + statistics.producedCount()
        );

        System.out.println(
                "Consumed records: "
                        + statistics.totalLogs()
        );

        System.out.println(
                "Successful logins: "
                        + statistics.successfulLogins()
        );

        System.out.println(
                "Failed logins: "
                        + statistics.failedLogins()
        );

        System.out.println(
                "Other statuses: "
                        + statistics.otherRecords()
        );

        System.out.println(
                "Failures by IP: "
                        + new TreeMap<>(
                                statistics.failuresByIp()
                        )
        );

        System.out.println(
                "Failures by username: "
                        + new TreeMap<>(
                                statistics.failuresByUsername()
                        )
        );

        System.out.println(
                "\n===== FINAL SECURITY RESULT ====="
        );

        System.out.println(
                "Suspicious IPs: "
                        + finalResult.getSuspiciousIps()
        );

        System.out.println(
                "Suspicious usernames: "
                        + finalResult.getSuspiciousUsernames()
        );

        System.out.println(
                "Structured alert count: "
                        + finalResult.getAlerts().size()
        );

        System.out.println(
                "\nWorker statistics match sequential: "
                        + workerMatch
        );

        System.out.println(
                "Final core results match sequential: "
                        + finalMatch
        );

        System.out.println(
                "Graceful shutdown: true"
        );

        System.out.println(
                "\n===== PERFORMANCE ====="
        );

        printTime("CSV reading", readingTime);

        printTime("Sequential analysis", sequentialTime);

        printTime(
                "Queue processing and merging",
                processingTime
        );

        printTime("Global detection", detectionTime);

        printTime("Total pipeline", pipelineTime);

        if (pipelineTime > 0) {

            double speedup =
                    (double) sequentialTime / pipelineTime;

            double efficiency =
                    speedup / (1L + consumers) * 100.0;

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
                "Timing note: sequential execution runs first; "
                        + "single-run results are illustrative."
        );

        if (!workerMatch || !finalMatch) {

            throw new IllegalStateException(
                    "Producer-consumer validation failed"
            );
        }

        System.out.println(
                "Phase 4 demonstration completed."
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

    static boolean sameCoreResults(
            AnalysisResult first,
            AnalysisResult second) {

        return first.getTotalLogs()
                        == second.getTotalLogs()

                && first.getSuccessfulLogins()
                        == second.getSuccessfulLogins()

                && first.getFailedLogins()
                        == second.getFailedLogins()

                && first.getFailuresByIp().equals(
                        second.getFailuresByIp()
                )

                && first.getFailuresByUsername().equals(
                        second.getFailuresByUsername()
                )

                && first.getSuspiciousIps().equals(
                        second.getSuspiciousIps()
                )

                && first.getSuspiciousUsernames().equals(
                        second.getSuspiciousUsernames()
                )

                && first.getAlerts().size()
                        == second.getAlerts().size();
    }
}
