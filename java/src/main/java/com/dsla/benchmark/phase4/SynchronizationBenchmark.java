package com.dsla.benchmark.phase4;

import com.dsla.synchronization.CounterMode;
import com.dsla.synchronization.RaceConditionDemo;
import com.dsla.synchronization.RaceConditionDemo.CounterResult;
import com.dsla.benchmark.PerformanceMetrics;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SynchronizationBenchmark {

    public record Summary(
            CounterMode mode,
            int threads,
            int operations,
            int measuredRuns,
            int correctRuns,
            long totalLostUpdates,
            double medianMillis,
            double meanMillis,
            double deviationMillis,
            double throughput,
            double speedup,
            double efficiency,
            List<CounterResult> measurements) {

        public Summary {

            measurements = List.copyOf(measurements);
        }

        public boolean reliable() {

            return correctRuns == measuredRuns;
        }
    }

    public Summary benchmark(
            CounterMode mode,
            int threads,
            int totalOperations,
            int warmups,
            int runs)
            throws InterruptedException {

        if (threads < 1
                || totalOperations < 1
                || totalOperations % threads != 0
                || warmups < 0
                || runs < 1) {

            throw new IllegalArgumentException(
                "Invalid synchronization benchmark settings"
            );
        }

        RaceConditionDemo demo =
                new RaceConditionDemo();

        int increments = totalOperations / threads;

        double[] baseline = new double[runs];

        double[] measured = new double[runs];

        List<CounterResult> measurements =
                new ArrayList<>();

        for (int i = 0; i < warmups; i++) {

            demo.run(mode, 1, totalOperations);

            demo.run(mode, threads, increments);
        }

        int correctRuns = 0;

        long lostUpdates = 0;

        for (int i = 0; i < runs; i++) {

            CounterResult serial;

            CounterResult parallel;

            if (i % 2 == 0) {

                serial = demo.run(
                    mode, 1, totalOperations
                );

                parallel = demo.run(
                    mode, threads, increments
                );

            } else {

                parallel = demo.run(
                    mode, threads, increments
                );

                serial = demo.run(
                    mode, 1, totalOperations
                );
            }

            if (!serial.correct()) {

                throw new IllegalStateException(
                    "Single-thread counter is incorrect"
                );
            }

            baseline[i] = serial.milliseconds();

            measured[i] = parallel.milliseconds();

            measurements.add(parallel);

            if (parallel.correct()) {

                correctRuns++;
            }

            lostUpdates += parallel.lostUpdates();
        }

        if (mode != CounterMode.UNSAFE
                && correctRuns != runs) {

            throw new IllegalStateException(
                "Protected counter lost updates"
            );
        }

        double baselineMedian =
                PerformanceMetrics.median(baseline);

        double median =
                PerformanceMetrics.median(measured);

        boolean reliable =
                correctRuns == runs
                && mode != CounterMode.UNSAFE;

        return new Summary(
            mode,
            threads,
            totalOperations,
            runs,
            correctRuns,
            lostUpdates,
            median,
            PerformanceMetrics.average(measured),
            PerformanceMetrics.standardDeviation(measured),

            PerformanceMetrics.throughput(
                totalOperations, median
            ),

            reliable
                ? PerformanceMetrics.speedup(
                    baselineMedian, median
                )
                : Double.NaN,

            reliable
                ? PerformanceMetrics.efficiency(
                    baselineMedian,
                    median,
                    threads
                )
                : Double.NaN,

            measurements
        );
    }

    public List<Summary> runAll(
            int totalOperations,
            int warmups,
            int runs,
            int[] threads)
            throws InterruptedException {

        List<Summary> results =
                new ArrayList<>();

        for (CounterMode mode : CounterMode.values()) {

            for (int count : threads) {

                results.add(
                    benchmark(
                        mode,
                        count,
                        totalOperations,
                        warmups,
                        runs
                    )
                );
            }
        }

        return List.copyOf(results);
    }

    public void export(
            List<Summary> results,
            Path directory)
            throws IOException {

        Files.createDirectories(directory);

        StringBuilder summary = new StringBuilder(
            "mode,threads,operations,runs,correct_runs,"
            + "lost_updates,median_ms,mean_ms,stddev_ms,"
            + "attempted_throughput,speedup,efficiency_percent\n"
        );

        StringBuilder raw = new StringBuilder(
            "mode,threads,run,expected,actual,lost_updates,"
            + "time_ms,attempted_throughput,retained_throughput\n"
        );

        StringBuilder markdown = new StringBuilder(
            "# Phase 4 Synchronization Benchmark\n\n"
            + "Fixed total workload per configuration.\n"
            + "Worker pool creation is excluded from timing.\n"
            + "Unsafe counter timings are not correctness-qualified speedups.\n"
            + "Speedup compares against one worker using the same technique.\n\n"
            + "| Mode | Threads | Median ms | Correct runs | "
            + "Lost updates | Attempted ops/s | Speedup | Efficiency % |\n"
            + "|---|---:|---:|---:|---:|---:|---:|---:|\n"
        );

        for (Summary result : results) {

            summary.append(
                String.format(
                    Locale.ROOT,
                    "%s,%d,%d,%d,%d,%d,%.6f,%.6f,"
                    + "%.6f,%.3f,%s,%s%n",

                    result.mode(),
                    result.threads(),
                    result.operations(),
                    result.measuredRuns(),
                    result.correctRuns(),
                    result.totalLostUpdates(),
                    result.medianMillis(),
                    result.meanMillis(),
                    result.deviationMillis(),
                    result.throughput(),
                    formatMetric(result.speedup()),
                    formatMetric(result.efficiency())
                )
            );

            markdown.append(
                String.format(
                    Locale.ROOT,
                    "| %s | %d | %.4f | %d/%d | %d "
                    + "| %.2f | %s | %s |%n",

                    result.mode(),
                    result.threads(),
                    result.medianMillis(),
                    result.correctRuns(),
                    result.measuredRuns(),
                    result.totalLostUpdates(),
                    result.throughput(),
                    formatMetric(result.speedup()),
                    formatMetric(result.efficiency())
                )
            );

            int number = 1;

            for (CounterResult run : result.measurements()) {

                raw.append(
                    String.format(
                        Locale.ROOT,
                        "%s,%d,%d,%d,%d,%d,%.6f,%.3f,%.3f%n",

                        run.mode(),
                        run.threads(),
                        number++,
                        run.expected(),
                        run.actual(),
                        run.lostUpdates(),
                        run.milliseconds(),
                        run.attemptedThroughput(),
                        run.retainedThroughput()
                    )
                );
            }
        }

        Files.writeString(
            directory.resolve("synchronization-summary.csv"),
            summary.toString()
        );

        Files.writeString(
            directory.resolve("synchronization-raw.csv"),
            raw.toString()
        );

        Files.writeString(
            directory.resolve("synchronization-report.md"),
            markdown.toString()
        );
    }

    private String formatMetric(double value) {

        return Double.isFinite(value)

                ? String.format(Locale.ROOT, "%.6f", value)

                : "NA";
    }

    public static void main(String[] args)
            throws Exception {

        if (args.length != 4) {

            throw new IllegalArgumentException(
                "Usage: SynchronizationBenchmark "
                + "<output-directory> <operations> "
                + "<warmups> <runs>"
            );
        }

        SynchronizationBenchmark benchmark =
                new SynchronizationBenchmark();

        List<Summary> results =
                benchmark.runAll(
                    Integer.parseInt(args[1]),
                    Integer.parseInt(args[2]),
                    Integer.parseInt(args[3]),
                    new int[]{1, 2, 4, 8}
                );

        benchmark.export(
            results,
            Path.of(args[0])
        );

        System.out.println(
            "Synchronization configurations: "
            + results.size()
        );
    }
}