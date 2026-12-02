package com.dsla.benchmark;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

public final class BenchmarkReportExporter {

    public void exportAll(
            List<BenchmarkResult> results,
            Path directory) throws IOException {

        Files.createDirectories(directory);

        exportSummary(
            results,
            directory.resolve(
                "benchmark-summary.csv"
            )
        );

        exportRawMeasurements(
            results,
            directory.resolve(
                "benchmark-raw.csv"
            )
        );

        exportMarkdown(
            results,
            directory.resolve(
                "benchmark-report.md"
            )
        );
    }

    public void exportSummary(
            List<BenchmarkResult> results,
            Path output) throws IOException {

        StringBuilder csv = new StringBuilder();

        csv.append(
            "dataset,records,worker_mode,"
            + "requested_threads,actual_threads,"
            + "warmup_runs,measured_runs,"
            + "sequential_mean_ms,parallel_mean_ms,"
            + "sequential_median_ms,parallel_median_ms,"
            + "sequential_stddev_ms,parallel_stddev_ms,"
            + "speedup,efficiency_percent,"
            + "time_reduction_percent,overhead_ms,"
            + "sequential_records_per_second,"
            + "parallel_records_per_second,"
            + "results_match\n"
        );

        for (BenchmarkResult result : results) {

            csv.append(
                String.format(
                    Locale.ROOT,
                    "%s,%d,%s,%d,%d,%d,%d,"
                    + "%.6f,%.6f,%.6f,%.6f,"
                    + "%.6f,%.6f,%.6f,%.6f,"
                    + "%.6f,%.6f,%.3f,%.3f,%b%n",

                    escapeCsv(result.getDataset()),
                    result.getRecords(),
                    escapeCsv(result.getWorkerMode()),
                    result.getRequestedThreads(),
                    result.getActualThreads(),
                    result.getWarmupRuns(),
                    result.getMeasuredRuns(),

                    result.getSequentialAverage(),
                    result.getParallelAverage(),

                    result.getSequentialMedian(),
                    result.getParallelMedian(),

                    result.getSequentialDeviation(),
                    result.getParallelDeviation(),

                    result.getSpeedup(),
                    result.getEfficiency(),
                    result.getTimeReduction(),
                    result.getOverhead(),

                    result.getSequentialThroughput(),
                    result.getParallelThroughput(),

                    result.isResultsMatch()
                )
            );
        }

        write(output, csv.toString());
    }

    public void exportRawMeasurements(
            List<BenchmarkResult> results,
            Path output) throws IOException {

        StringBuilder csv = new StringBuilder();

        csv.append(
            "dataset,records,worker_mode,"
            + "requested_threads,actual_threads,"
            + "run,sequential_ms,parallel_ms\n"
        );

        for (BenchmarkResult result : results) {

            double[] sequential =
                    result.getSequentialTimes();

            double[] parallel =
                    result.getParallelTimes();

            for (int i = 0; i < sequential.length; i++) {

                csv.append(
                    String.format(
                        Locale.ROOT,
                        "%s,%d,%s,%d,%d,%d,%.6f,%.6f%n",

                        escapeCsv(result.getDataset()),
                        result.getRecords(),
                        escapeCsv(result.getWorkerMode()),
                        result.getRequestedThreads(),
                        result.getActualThreads(),

                        i + 1,

                        sequential[i],
                        parallel[i]
                    )
                );
            }
        }

        write(output, csv.toString());
    }

    public void exportMarkdown(
            List<BenchmarkResult> results,
            Path output) throws IOException {

        StringBuilder report = new StringBuilder();

        report.append(
            "# Phase 3 — Performance Benchmark Report\n\n"
        );

        report.append(
            "Contributor: Mahnoor Fatima\n\n"
        );

        report.append("## Execution Environment\n\n");

        report.append("- Java: ")
              .append(System.getProperty("java.version"))
              .append("\n");

        report.append("- OS: ")
              .append(System.getProperty("os.name"))
              .append(" ")
              .append(System.getProperty("os.arch"))
              .append("\n");

        report.append("- Available logical processors: ")
              .append(
                  Runtime.getRuntime()
                         .availableProcessors()
              )
              .append("\n");

        report.append("- Maximum JVM heap (MiB): ")
              .append(
                  Runtime.getRuntime().maxMemory()
                  / (1024 * 1024)
              )
              .append("\n");

        report.append("- Generated at: ")
              .append(java.time.Instant.now())
              .append("\n\n");

        report.append("## Benchmark Methodology\n\n");

        report.append(
            "- Analysis method timing using System.nanoTime().\n"
            + "- Input loading and reporting are excluded.\n"
            + "- Thread creation, joining and merging are included.\n"
            + "- Warm-up executions are excluded.\n"
            + "- Median execution times determine performance metrics.\n"
            + "- Every measured result is checked against a sequential reference.\n\n"
        );

        report.append("## Performance Results\n\n");

        report.append(
            "| Dataset | Records | Mode | Requested | Actual | "
            + "Warmups | Runs | Sequential ms | Parallel ms | "
            + "Speedup | Efficiency | Match |\n"
        );

        report.append(
            "|---|---:|---|---:|---:|---:|---:|"
            + "---:|---:|---:|---:|---|\n"
        );

        for (BenchmarkResult result : results) {

            report.append(
                String.format(
                    Locale.ROOT,
                    "| %s | %d | %s | %d | %d | "
                    + "%d | %d | %.4f | %.4f | "
                    + "%.4f | %.2f%% | %s |%n",

                    escapeMarkdown(result.getDataset()),
                    result.getRecords(),
                    escapeMarkdown(result.getWorkerMode()),
                    result.getRequestedThreads(),
                    result.getActualThreads(),
                    result.getWarmupRuns(),
                    result.getMeasuredRuns(),

                    result.getSequentialMedian(),
                    result.getParallelMedian(),

                    result.getSpeedup(),
                    result.getEfficiency(),

                    result.isResultsMatch()
                            ? "PASS"
                            : "FAIL"
                )
            );
        }

        long fasterConfigurations =
                results.stream()
                    .filter(r -> r.getSpeedup() > 1)
                    .count();

        long equalConfigurations =
                results.stream()
                    .filter(r -> r.getSpeedup() == 1)
                    .count();

        long slowerConfigurations =
                results.size()
                - fasterConfigurations
                - equalConfigurations;

        report.append("\n## Observations\n\n");

        report.append("- Total configurations: ")
              .append(results.size())
              .append("\n");

        report.append("- Parallel faster: ")
              .append(fasterConfigurations)
              .append("\n");

        report.append("- Parallel slower: ")
              .append(slowerConfigurations)
              .append("\n");

        report.append("- Equal measured performance: ")
              .append(equalConfigurations)
              .append("\n");

        report.append(
            "- Speedup below one indicates a slowdown.\n"
            + "- Efficiency uses actual worker count.\n"
            + "- Efficiency is not measured CPU utilization.\n"
            + "- Small differences may reflect timing variability.\n"
            + "- The current analyzer retains a sequential detection stage.\n"
            + "- Performance depends on hardware, JVM and workload.\n\n"
        );

        report.append("## Measurement Files\n\n");

        report.append(
            "- [Summary CSV](benchmark-summary.csv)\n"
            + "- [Raw measurements CSV](benchmark-raw.csv)\n"
        );

        write(output, report.toString());
    }

    private String escapeCsv(String value) {

        return "\""
                + value.replace("\"", "\"\"")
                + "\"";
    }

    private String escapeMarkdown(String value) {

        return value
                .replace("|", "\\|")
                .replace("\r", " ")
                .replace("\n", " ");
    }

    private void write(
            Path output,
            String content) throws IOException {

        Path parent = output.getParent();

        if (parent != null) {

            Files.createDirectories(parent);
        }

        Files.writeString(
            output,
            content,
            StandardCharsets.UTF_8
        );
    }
}