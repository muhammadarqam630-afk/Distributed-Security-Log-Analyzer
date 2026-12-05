package com.dsla.benchmark.phase4;

import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;
import com.dsla.sequential.SequentialAnalyzer;
import com.dsla.parallel.MultithreadedAnalyzer;
import com.dsla.benchmark.ResultValidator;
import com.dsla.benchmark.PerformanceMetrics;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class PipelineBenchmark {

    private final PipelineAnalyzer pipeline;

    private final ResultValidator validator =
            new ResultValidator();

    public PipelineBenchmark(PipelineAnalyzer pipeline) {

        this.pipeline = Objects.requireNonNull(pipeline);
    }

    public record Measurement(
            double sequentialMillis,
            double parallelMillis,
            double pipelineMillis) {
    }

    public record Result(
            String dataset,
            int records,
            int consumers,
            int queueCapacity,
            int warmups,
            List<Measurement> measurements) {

        public Result {

            measurements = List.copyOf(measurements);

            if (records < 1
                    || consumers < 1
                    || queueCapacity < 1
                    || measurements.isEmpty()) {

                throw new IllegalArgumentException(
                    "Invalid benchmark result"
                );
            }
        }

        public double sequentialMedian() {

            return PerformanceMetrics.median(
                measurements.stream()
                    .mapToDouble(
                        Measurement::sequentialMillis
                    )
                    .toArray()
            );
        }

        public double parallelMedian() {

            return PerformanceMetrics.median(
                measurements.stream()
                    .mapToDouble(
                        Measurement::parallelMillis
                    )
                    .toArray()
            );
        }

        public double pipelineMedian() {

            return PerformanceMetrics.median(
                measurements.stream()
                    .mapToDouble(
                        Measurement::pipelineMillis
                    )
                    .toArray()
            );
        }

        public double speedup() {

            return PerformanceMetrics.speedup(
                sequentialMedian(),
                pipelineMedian()
            );
        }

        public double consumerEfficiency() {

            return PerformanceMetrics.efficiency(
                sequentialMedian(),
                pipelineMedian(),
                consumers
            );
        }

        public double workerEfficiency() {

            return PerformanceMetrics.efficiency(
                sequentialMedian(),
                pipelineMedian(),
                consumers + 1
            );
        }

        public double throughput() {

            return PerformanceMetrics.throughput(
                records,
                pipelineMedian()
            );
        }

        public double pipelineDeviation() {

            return PerformanceMetrics.standardDeviation(
                measurements.stream()
                    .mapToDouble(
                        Measurement::pipelineMillis
                    )
                    .toArray()
            );
        }
    }

    private record TimedResult(
            AnalysisResult result,
            double millis) {
    }

    @FunctionalInterface
    private interface Operation {

        AnalysisResult execute()
                throws InterruptedException;
    }

    public Result benchmark(
            String dataset,
            List<LogEntry> logs,
            int consumers,
            int capacity,
            int warmups,
            int runs)
            throws InterruptedException {

        if (logs.isEmpty()
                || consumers < 1
                || capacity < 1
                || warmups < 0
                || runs < 1) {

            throw new IllegalArgumentException(
                "Invalid pipeline benchmark settings"
            );
        }

        List<LogEntry> input =
                List.copyOf(logs);

        SequentialAnalyzer sequential =
                new SequentialAnalyzer(5);

        MultithreadedAnalyzer parallel =
                new MultithreadedAnalyzer(
                    consumers
                );

        AnalysisResult reference =
                sequential.analyze(input);

        Operation[] operations = {

            () -> sequential.analyze(input),

            () -> parallel.analyze(input, 5),

            () -> pipeline.analyze(
                input,
                consumers,
                capacity
            )
        };

        List<Measurement> measurements =
                new ArrayList<>();

        for (int run = -warmups; run < runs; run++) {

            TimedResult[] results =
                    new TimedResult[3];

            int rotation =
                    Math.floorMod(run, 3);

            for (int position = 0; position < 3; position++) {

                int index =
                        (rotation + position) % 3;

                results[index] =
                        measure(operations[index]);
            }

            String[] analyzerNames = {
    "Sequential",
    "Phase 3 Multithreaded",
    "Phase 4 Producer-Consumer"
};

for (int index = 0; index < results.length; index++) {

    try {

        validator.requireMatch(
            reference,
            results[index].result()
        );

    } catch (IllegalStateException e) {

        throw new IllegalStateException(
            "Analyzer: " + analyzerNames[index]
            + " | Dataset: " + dataset
            + " | Consumers: " + consumers
            + " | Queue capacity: " + capacity
            + " | Run: " + run
            + " | " + e.getMessage(),
            e
        );
    }
}

            if (run >= 0) {

                measurements.add(
                    new Measurement(
                        results[0].millis(),
                        results[1].millis(),
                        results[2].millis()
                    )
                );
            }
        }

        return new Result(
            dataset,
            input.size(),
            consumers,
            capacity,
            warmups,
            measurements
        );
    }

    private TimedResult measure(Operation operation)
            throws InterruptedException {

        long start = System.nanoTime();

        AnalysisResult result =
                operation.execute();

        long elapsed =
                System.nanoTime() - start;

        return new TimedResult(
            result,
            Math.max(1, elapsed) / 1_000_000.0
        );
    }
}