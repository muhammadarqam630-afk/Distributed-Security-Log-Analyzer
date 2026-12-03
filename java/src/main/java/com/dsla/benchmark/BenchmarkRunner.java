package com.dsla.benchmark;

import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;
import com.dsla.sequential.SequentialAnalyzer;
import com.dsla.parallel.MultithreadedAnalyzer;
import com.dsla.parallel.MultithreadedAnalyzer.WorkerMode;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class BenchmarkRunner {

    private final int warmupRuns;

    private final int measuredRuns;

    private final int failureThreshold;

    private final ResultValidator validator =
            new ResultValidator();

    public BenchmarkRunner() {

        this(2, 5, 5);
    }

    public BenchmarkRunner(
            int warmupRuns,
            int measuredRuns,
            int failureThreshold) {

        if (warmupRuns < 0
                || measuredRuns < 1
                || failureThreshold < 1) {

            throw new IllegalArgumentException(
                "Invalid benchmark settings"
            );
        }

        this.warmupRuns = warmupRuns;

        this.measuredRuns = measuredRuns;

        this.failureThreshold = failureThreshold;
    }

    public BenchmarkResult benchmark(
            String dataset,
            List<LogEntry> logs,
            int requestedThreads,
            WorkerMode workerMode)
            throws InterruptedException {

        Objects.requireNonNull(dataset);

        Objects.requireNonNull(logs);

        Objects.requireNonNull(workerMode);

        if (logs.isEmpty()) {

            throw new IllegalArgumentException(
                "Cannot benchmark an empty dataset"
            );
        }

        if (requestedThreads < 1) {

            throw new IllegalArgumentException(
                "Thread count must be positive"
            );
        }

        List<LogEntry> input = List.copyOf(logs);

        SequentialAnalyzer sequentialAnalyzer =
                new SequentialAnalyzer(
                    failureThreshold
                );

        MultithreadedAnalyzer parallelAnalyzer =
                new MultithreadedAnalyzer(
                    requestedThreads,
                    workerMode
                );

        int actualThreads =
                parallelAnalyzer.getActualThreadCount(
                    input.size()
                );

        // Establish the expected security result.
        AnalysisResult reference =
                sequentialAnalyzer.analyze(input);

        // Warm-up runs are not recorded.
        for (int i = 0; i < warmupRuns; i++) {

            AnalysisResult sequential =
                    sequentialAnalyzer.analyze(input);

            AnalysisResult parallel =
                    parallelAnalyzer.analyze(
                        input,
                        failureThreshold
                    );

            validator.requireMatch(
                reference, sequential
            );

            validator.requireMatch(
                reference, parallel
            );
        }

        double[] sequentialTimes =
                new double[measuredRuns];

        double[] parallelTimes =
                new double[measuredRuns];

        for (int i = 0; i < measuredRuns; i++) {

            TimedResult sequential;

            TimedResult parallel;

            // Alternate execution order to reduce bias.
            if (i % 2 == 0) {

                sequential = measureSequential(
                    sequentialAnalyzer,
                    input
                );

                parallel = measureParallel(
                    parallelAnalyzer,
                    input
                );

            } else {

                parallel = measureParallel(
                    parallelAnalyzer,
                    input
                );

                sequential = measureSequential(
                    sequentialAnalyzer,
                    input
                );
            }

            // Correctness validation is outside timing.
            validator.requireMatch(
                reference,
                sequential.result()
            );

            validator.requireMatch(
                reference,
                parallel.result()
            );

            sequentialTimes[i] =
                    sequential.milliseconds();

            parallelTimes[i] =
                    parallel.milliseconds();
        }

        return new BenchmarkResult(
            dataset,
            input.size(),
            workerMode.name(),
            requestedThreads,
            actualThreads,
            warmupRuns,
            sequentialTimes,
            parallelTimes,
            true
        );
    }

    public List<BenchmarkResult> benchmarkAll(
            String dataset,
            List<LogEntry> logs,
            int[] threadCounts,
            WorkerMode[] workerModes)
            throws InterruptedException {

        Objects.requireNonNull(threadCounts);

        Objects.requireNonNull(workerModes);

        if (threadCounts.length == 0
                || workerModes.length == 0) {

            throw new IllegalArgumentException(
                "Benchmark configurations cannot be empty"
            );
        }

        List<BenchmarkResult> results =
                new ArrayList<>();

        for (WorkerMode workerMode : workerModes) {

            for (int threads : threadCounts) {

                results.add(
                    benchmark(
                        dataset,
                        logs,
                        threads,
                        workerMode
                    )
                );
            }
        }

        return List.copyOf(results);
    }

    private TimedResult measureSequential(
            SequentialAnalyzer analyzer,
            List<LogEntry> logs) {

        long start = System.nanoTime();

        AnalysisResult result =
                analyzer.analyze(logs);

        long end = System.nanoTime();

        return new TimedResult(
            result,
            toMillis(end - start)
        );
    }

    private TimedResult measureParallel(
            MultithreadedAnalyzer analyzer,
            List<LogEntry> logs)
            throws InterruptedException {

        long start = System.nanoTime();

        AnalysisResult result =
                analyzer.analyze(
                    logs,
                    failureThreshold
                );

        long end = System.nanoTime();

        return new TimedResult(
            result,
            toMillis(end - start)
        );
    }

    private double toMillis(long nanos) {

        if (nanos <= 0) {

            throw new IllegalStateException(
                "Timer resolution was insufficient"
            );
        }

        return nanos / 1_000_000.0;
    }

    private record TimedResult(
            AnalysisResult result,
            double milliseconds) {
    }
}