package com.dsla.benchmark.phase14;

import com.dsla.benchmark.phase5.ForkJoinAdapter;
import com.dsla.benchmark.phase5.FourModeBenchmark;
import com.dsla.reader.LogReader;

import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import com.dsla.finalbench.ComparisonMain;

/** Thread sweep using the existing four-mode benchmark and its result-equivalence check. */
public final class ParallelEvaluation {
    private ParallelEvaluation() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 7) {
            throw new IllegalArgumentException(
                    "Usage: ParallelEvaluation <csv> <threads,...> <task-threshold> "
                            + "<queue-capacity> <failure-threshold> <warmups> <runs>");
        }
        var counts = Arrays.stream(args[1].split(",", -1)).map(String::strip)
                .map(Integer::parseInt).distinct().toList();
        int taskThreshold = Integer.parseInt(args[2]);
        int queueCapacity = Integer.parseInt(args[3]);
        int failureThreshold = Integer.parseInt(args[4]);
        int warmups = Integer.parseInt(args[5]);
        int runs = Integer.parseInt(args[6]);
        var dataset = Path.of(args[0]);
        String datasetHash = ComparisonMain.sha(dataset);
        var reader = new LogReader();
        var logs = reader.readLogs(args[0]);
        if (reader.getInvalidRecords() != 0) {
            throw new IllegalArgumentException("Use an input with no invalid records for this benchmark.");
        }
        if (counts.stream().anyMatch(count -> count < 1 || count > logs.size())) {
            throw new IllegalArgumentException("Thread counts must be between 1 and the number of records.");
        }
        var benchmark = new FourModeBenchmark(new ForkJoinAdapter());
        var experiments = new ArrayList<FourModeBenchmark.Experiment>();
        for (int count : counts) {
            var settings = new FourModeBenchmark.Settings(count, taskThreshold, queueCapacity,
                    failureThreshold, warmups, runs);
            experiments.add(benchmark.benchmark(args[0], logs, settings));
        }
        if (!datasetHash.equals(ComparisonMain.sha(dataset))) {
            throw new IllegalStateException("Dataset changed during the sweep.");
        }
        writeSummary(experiments, datasetHash, System.out);
    }

    static void writeSummary(List<FourModeBenchmark.Experiment> experiments, String datasetHash, PrintStream output) {
        output.println("records,requested_parallelism,mode,workers,warmups,runs,task_threshold,"
                + "queue_capacity,failure_threshold,median_ms,speedup,efficiency_percent,"
                + "records_per_second,mean_steals,mean_leaf_tasks,mean_heap_before_bytes,"
                + "mean_heap_after_bytes,mean_heap_change_bytes,security_equivalence,dataset_sha256,timing_scope");
        for (var experiment : experiments) {
            var settings = experiment.settings();
            for (var mode : FourModeBenchmark.Mode.values()) {
                int workers = experiment.workers(mode);
                double median = experiment.median(mode);
                double speedup = experiment.speedup(mode);
                var samples = experiment.forMode(mode);
                double heapBefore = samples.stream().mapToLong(FourModeBenchmark.Measurement::heapBeforeBytes)
                        .average().orElseThrow();
                double heapAfter = samples.stream().mapToLong(FourModeBenchmark.Measurement::heapAfterBytes)
                        .average().orElseThrow();
                output.printf(Locale.ROOT, "%d,%d,%s,%d,%d,%d,%d,%d,%d,%.6f,%.6f,%.4f,"
                                + "%.3f,%s,%s,%.1f,%.1f,%.1f,PASS,%s,parsed_to_global%n",
                        experiment.records(), settings.parallelism(), mode, workers, settings.warmups(),
                        settings.runs(), settings.threshold(), settings.queueCapacity(),
                        settings.failureThreshold(), median, speedup, 100 * speedup / workers,
                        1000 * experiment.records() / median,
                        optionalMetric(experiment.meanSteals(mode)),
                        optionalMetric(experiment.meanLeaves(mode)), heapBefore, heapAfter, heapAfter - heapBefore,
                        datasetHash);
            }
        }
    }

    private static String optionalMetric(double value) {
        return Double.isFinite(value) ? String.format(Locale.ROOT, "%.3f", value) : "";
    }
}
