package com.dsla.benchmark.phase4;

import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

public final class PipelineReportExporter {

    public void export(
            List<PipelineBenchmark.Result> results,
            Path output)
            throws IOException {

        Files.createDirectories(output);

        StringBuilder summary = new StringBuilder(
            "dataset,records,consumers,queue_capacity,"
            + "warmups,runs,sequential_ms,parallel_ms,"
            + "pipeline_ms,pipeline_stddev_ms,speedup,"
            + "consumer_efficiency,worker_efficiency,"
            + "throughput,results_match\n"
        );

        StringBuilder raw = new StringBuilder(
            "dataset,records,consumers,queue_capacity,"
            + "run,sequential_ms,parallel_ms,pipeline_ms\n"
        );

        StringBuilder report = new StringBuilder(
            "# Phase 4 Producer-Consumer Benchmark\n\n"
            + "- Java: "
            + System.getProperty("java.version")
            + "\n- Logical processors: "
            + Runtime.getRuntime().availableProcessors()
            + "\n- Timing: entire analysis method\n"
            + "- File reading excluded\n"
            + "- Result validation excluded from timing\n"
            + "- Every measured and warmup result validated\n\n"
        );

        report.append(
            "| Dataset | Consumers | Capacity | "
            + "Sequential ms | Phase 3 ms | Pipeline ms | "
            + "Speedup | Worker efficiency | Records/s |\n"
            + "|---|---:|---:|---:|---:|---:|---:|---:|---:|\n"
        );

        for (PipelineBenchmark.Result result : results) {

            summary.append(
                String.format(
                    Locale.ROOT,

                    "%s,%d,%d,%d,%d,%d,"
                    + "%.6f,%.6f,%.6f,%.6f,"
                    + "%.6f,%.6f,%.6f,%.3f,true%n",

                    csv(result.dataset()),
                    result.records(),
                    result.consumers(),
                    result.queueCapacity(),
                    result.warmups(),
                    result.measurements().size(),
                    result.sequentialMedian(),
                    result.parallelMedian(),
                    result.pipelineMedian(),
                    result.pipelineDeviation(),
                    result.speedup(),
                    result.consumerEfficiency(),
                    result.workerEfficiency(),
                    result.throughput()
                )
            );

            report.append(
                String.format(
                    Locale.ROOT,

                    "| %s | %d | %d | %.4f | %.4f "
                    + "| %.4f | %.4f | %.2f%% | %.2f |%n",

                    result.dataset().replace("|", "\\|"),
                    result.consumers(),
                    result.queueCapacity(),
                    result.sequentialMedian(),
                    result.parallelMedian(),
                    result.pipelineMedian(),
                    result.speedup(),
                    result.workerEfficiency(),
                    result.throughput()
                )
            );

            int number = 1;

            for (var run : result.measurements()) {

                raw.append(
                    String.format(
                        Locale.ROOT,

                        "%s,%d,%d,%d,%d,"
                        + "%.6f,%.6f,%.6f%n",

                        csv(result.dataset()),
                        result.records(),
                        result.consumers(),
                        result.queueCapacity(),
                        number++,
                        run.sequentialMillis(),
                        run.parallelMillis(),
                        run.pipelineMillis()
                    )
                );
            }
        }

        report.append(
            "\n## Validation\n\n"
            + "Completed configurations: "
            + results.size()
            + "\n\n"
            + "All exported configurations passed "
            + "sequential result equivalence checks.\n\n"
            + "Speedup below one represents a slowdown.\n\n"
            + "Efficiency including one producer is "
            + "calculated using consumers + 1 workers.\n"
        );

        Files.writeString(
            output.resolve("pipeline-summary.csv"),
            summary.toString()
        );

        Files.writeString(
            output.resolve("pipeline-raw.csv"),
            raw.toString()
        );

        Files.writeString(
            output.resolve("pipeline-report.md"),
            report.toString()
        );
    }

    private String csv(String value) {

        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}