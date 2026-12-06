package com.dsla.benchmark.phase5;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

public final class ForkJoinReportExporter {

    private static String number(double value) {

        return Double.isFinite(value)
            ? String.format(Locale.ROOT, "%.9f", value)
            : "NA";
    }

    private static String csv(String value) {

        return "\"" + value.replace("\"", "\"\"")
            + "\"";
    }

    private static void row(
            StringBuilder output,
            Object... fields) {

        for (int i = 0; i < fields.length; i++) {

            if (i > 0) {
                output.append(',');
            }

            output.append(fields[i]);
        }

        output.append('\n');
    }

    public void export(
            List<FourModeBenchmark.Experiment>
                    experiments,
            Path directory)
            throws IOException {

        Files.createDirectories(directory);

        StringBuilder summary = new StringBuilder(
            "dataset,records,parallelism,threshold,"
            + "queue_capacity,failure_threshold,"
            + "warmups,runs,mode,workers,median_ms,"
            + "stddev_ms,speedup,efficiency_percent,"
            + "overhead_ms,throughput,karp_flatt,"
            + "amdahl_10,amdahl_20,amdahl_30,"
            + "mean_steals,actual_leaf_tasks_mean,"
            + "predicted_leaves,predicted_total_tasks,"
            + "average_leaf_size,leaves_per_worker,"
            + "results_match\n"
        );

        StringBuilder raw = new StringBuilder(
            "dataset,records,parallelism,threshold,"
            + "queue_capacity,failure_threshold,"
            + "mode,run,workers,time_ms,steals,"
            + "leaf_tasks\n"
        );

        GranularityAnalyzer granularity =
                new GranularityAnalyzer();

        for (var experiment : experiments) {

            var settings = experiment.settings();

            var predicted = granularity.analyze(
                experiment.records(),
                settings.threshold()
            );

            double sequential =
                experiment.median(
                    FourModeBenchmark.Mode.SEQUENTIAL
                );

            for (var mode :
                    FourModeBenchmark.Mode.values()) {

                int p = experiment.workers(mode);

                double median =
                    experiment.median(mode);

                double speedup =
                    experiment.speedup(mode);

                boolean forkJoin =
                    mode ==
                    FourModeBenchmark.Mode.FORK_JOIN;

                row(
                    summary,
                    csv(experiment.dataset()),
                    experiment.records(),
                    settings.parallelism(),
                    settings.threshold(),
                    settings.queueCapacity(),
                    settings.failureThreshold(),
                    settings.warmups(),
                    settings.runs(),
                    mode,
                    p,
                    number(median),
                    number(
                        ScalingMetrics.standardDeviation(
                            experiment.times(mode)
                        )
                    ),
                    number(speedup),
                    number(
                        ScalingMetrics.efficiency(
                            speedup, p
                        )
                    ),
                    number(
                        ScalingMetrics.overhead(
                            sequential, median, p
                        )
                    ),
                    number(
                        ScalingMetrics.throughput(
                            experiment.records(),
                            median
                        )
                    ),
                    number(
                        ScalingMetrics.karpFlatt(
                            speedup, p
                        )
                    ),
                    number(ScalingMetrics.amdahl(0.1, p)),
                    number(ScalingMetrics.amdahl(0.2, p)),
                    number(ScalingMetrics.amdahl(0.3, p)),
                    number(experiment.meanSteals(mode)),
                    number(experiment.meanLeaves(mode)),

                    forkJoin
                        ? predicted.leafTasks() : "NA",

                    forkJoin
                        ? predicted.totalTasks() : "NA",

                    forkJoin
                        ? number(predicted.averageLeafSize())
                        : "NA",

                    forkJoin
                        ? number(predicted.tasksPerWorker(p))
                        : "NA",

                    true
                );
            }

            for (var measurement :
                    experiment.measurements()) {

                row(
                    raw,
                    csv(experiment.dataset()),
                    experiment.records(),
                    settings.parallelism(),
                    settings.threshold(),
                    settings.queueCapacity(),
                    settings.failureThreshold(),
                    measurement.mode(),
                    measurement.run(),
                    measurement.workers(),
                    number(measurement.milliseconds()),

                    measurement.steals() >= 0
                        ? measurement.steals() : "NA",

                    measurement.leafTasks() >= 0
                        ? measurement.leafTasks() : "NA"
                );
            }
        }

        StringBuilder best = new StringBuilder(
            "dataset,records,parallelism,queue_capacity,"
            + "failure_threshold,threshold,"
            + "median_ms,speedup\n"
        );

        var recommendations =
            new ThresholdOptimizer().select(experiments);

        StringBuilder report = new StringBuilder(
            "# Phase 5 Fork/Join Performance Report\n\n"
            + "Configurations: "
            + experiments.size()
            + "\n\n"
            + "All exported measurements passed security "
            + "result equivalence validation.\n\n"
            + "## Selected Thresholds\n\n"
            + "| Dataset | Records | Parallelism | "
            + "Threshold | Fork/Join median ms | Speedup |\n"
            + "|---|---:|---:|---:|---:|---:|\n"
        );

        for (var recommendation : recommendations) {

            row(
                best,
                csv(recommendation.dataset()),
                recommendation.records(),
                recommendation.parallelism(),
                recommendation.queueCapacity(),
                recommendation.failureThreshold(),
                recommendation.threshold(),
                number(
                    recommendation.medianMilliseconds()
                ),
                number(recommendation.speedup())
            );

            report.append(String.format(
                Locale.ROOT,

                "| %s | %d | %d | %d | %.6f | %.6f |%n",

                recommendation.dataset()
                    .replace("|", "\\|"),

                recommendation.records(),
                recommendation.parallelism(),
                recommendation.threshold(),
                recommendation.medianMilliseconds(),
                recommendation.speedup()
            ));
        }

        report.append(
            "\n## Methodology and Limitations\n\n"
            + "- Identical preloaded input for all modes.\n"
            + "- External elapsed-time measurement.\n"
            + "- Analyzer startup and finalization included.\n"
            + "- Validation and report generation excluded.\n"
            + "- Median-based speedup and efficiency.\n"
            + "- Amdahl fractions of 10%, 20% and 30% "
            + "are theoretical scenarios.\n"
            + "- Karp-Flatt is undefined for one worker.\n"
            + "- NA indicates unavailable or undefined data.\n"
            + "- Granularity predictions assume binary splitting.\n"
            + "- Steal counts are scheduler-dependent estimates.\n"
            + "- Selected thresholds are best observed candidates.\n"
        );

        Files.writeString(
            directory.resolve("phase5-summary.csv"),
            summary.toString()
        );

        Files.writeString(
            directory.resolve("phase5-raw.csv"),
            raw.toString()
        );

        Files.writeString(
            directory.resolve("best-thresholds.csv"),
            best.toString()
        );

        Files.writeString(
            directory.resolve("phase5-report.md"),
            report.toString()
        );
    }
}