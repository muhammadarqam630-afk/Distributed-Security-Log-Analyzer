package com.dsla.benchmark.phase5;

import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;
import com.dsla.sequential.SequentialAnalyzer;
import com.dsla.parallel.MultithreadedAnalyzer;
import com.dsla.producerconsumer.ProducerConsumerAnalyzer;
import com.dsla.benchmark.ResultValidator;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class FourModeBenchmark {

    public enum Mode {

        SEQUENTIAL,

        MULTITHREADED,

        PRODUCER_CONSUMER,

        FORK_JOIN
    }

    public record Settings(
            int parallelism,
            int threshold,
            int queueCapacity,
            int failureThreshold,
            int warmups,
            int runs) {

        public Settings {

            if (parallelism < 1
                    || threshold < 1
                    || queueCapacity < 1
                    || failureThreshold < 1
                    || warmups < 0
                    || runs < 1) {

                throw new IllegalArgumentException(
                    "Invalid benchmark settings"
                );
            }
        }
    }

    public record Measurement(
            Mode mode,
            int run,
            int workers,
            double milliseconds,
            long steals,
            long leafTasks,
            long heapBeforeBytes,
            long heapAfterBytes) {
        public Measurement(Mode mode, int run, int workers, double milliseconds, long steals, long leafTasks) {
            this(mode, run, workers, milliseconds, steals, leafTasks, -1, -1);
        }
    }

    public record Experiment(
            String dataset,
            int records,
            Settings settings,
            List<Measurement> measurements) {

        public Experiment {

            measurements = List.copyOf(measurements);
        }

        public List<Measurement> forMode(Mode mode) {

            return measurements.stream()
                .filter(row -> row.mode() == mode)
                .toList();
        }

        public double[] times(Mode mode) {

            return forMode(mode).stream()
                .mapToDouble(
                    Measurement::milliseconds
                )
                .toArray();
        }

        public double median(Mode mode) {

            return ScalingMetrics.median(
                times(mode)
            );
        }

        public int workers(Mode mode) {

            return forMode(mode).get(0).workers();
        }

        public double speedup(Mode mode) {

            return ScalingMetrics.speedup(
                median(Mode.SEQUENTIAL),
                median(mode)
            );
        }

        public double meanSteals(Mode mode) {

            List<Measurement> rows = forMode(mode);

            if (rows.stream().anyMatch(
                    row -> row.steals() < 0)) {

                return Double.NaN;
            }

            return rows.stream()
                .mapToLong(Measurement::steals)
                .average()
                .orElse(Double.NaN);
        }

        public double meanLeaves(Mode mode) {

            List<Measurement> rows = forMode(mode);

            if (rows.stream().anyMatch(
                    row -> row.leafTasks() < 0)) {

                return Double.NaN;
            }

            return rows.stream()
                .mapToLong(Measurement::leafTasks)
                .average()
                .orElse(Double.NaN);
        }
    }

    private record TimedExecution(
            AnalysisResult result,
            Measurement measurement) {
    }

    private final ForkJoinEngine forkJoin;

    private final ResultValidator validator =
            new ResultValidator();

    public FourModeBenchmark(
            ForkJoinEngine forkJoin) {

        this.forkJoin =
                Objects.requireNonNull(forkJoin);
    }

    public Experiment benchmark(
            String dataset,
            List<LogEntry> logs,
            Settings settings)
            throws InterruptedException {

        if (logs.isEmpty()) {

            throw new IllegalArgumentException(
                "Benchmark input cannot be empty"
            );
        }

        List<LogEntry> input =
                List.copyOf(logs);

        if (settings.parallelism() > input.size()) {

            throw new IllegalArgumentException(
                "Parallelism exceeds dataset size"
            );
        }

        AnalysisResult reference =
            new SequentialAnalyzer(
                settings.failureThreshold()
            ).analyze(input);

        Mode[] modes = Mode.values();

        List<Measurement> measurements =
                new ArrayList<>();

        for (int run = -settings.warmups();
                run < settings.runs(); run++) {

            int rotation =
                    Math.floorMod(run, modes.length);

            for (int position = 0;
                    position < modes.length;
                    position++) {

                Mode mode = modes[
                    (rotation + position)
                    % modes.length
                ];

                TimedExecution execution =
                    measure(
                        mode,
                        input,
                        settings,
                        run + 1
                    );

                try {

                    validator.requireMatch(
                        reference,
                        execution.result()
                    );

                } catch (IllegalStateException e) {

                    throw new IllegalStateException(
                        "Mode=" + mode
                        + " | dataset=" + dataset
                        + " | p=" + settings.parallelism()
                        + " | threshold="
                        + settings.threshold()
                        + " | run=" + run
                        + " | " + e.getMessage(),
                        e
                    );
                }

                if (run >= 0) {

                    measurements.add(
                        execution.measurement()
                    );
                }
            }
        }

        return new Experiment(
            dataset,
            input.size(),
            settings,
            measurements
        );
    }

    private TimedExecution measure(
            Mode mode,
            List<LogEntry> logs,
            Settings settings,
            int run)
            throws InterruptedException {

        AnalysisResult result;

        long steals = -1;

        long leaves = -1;

        int workers;

        long heapBefore = usedHeap();
        long start = System.nanoTime();

        switch (mode) {

            case SEQUENTIAL -> {

                workers = 1;

                result = new SequentialAnalyzer(
                    settings.failureThreshold()
                ).analyze(logs);
            }

            case MULTITHREADED -> {

                workers = settings.parallelism();

                result = new MultithreadedAnalyzer(
                    settings.parallelism(),
                    MultithreadedAnalyzer.WorkerMode
                        .RUNNABLE
                ).analyze(
                    logs,
                    settings.failureThreshold()
                );
            }

            case PRODUCER_CONSUMER -> {

                // One producer plus configured consumers.

                workers = settings.parallelism() + 1;

                result = new ProducerConsumerAnalyzer(
                    settings.parallelism(),
                    settings.queueCapacity()
                ).analyze(
                    logs,
                    settings.failureThreshold()
                );
            }

            case FORK_JOIN -> {

                workers = settings.parallelism();

                ForkJoinEngine.Execution execution =
                    forkJoin.analyze(
                        logs,
                        settings.parallelism(),
                        settings.threshold(),
                        settings.failureThreshold()
                    );

                result = execution.result();

                steals = execution.stealCount();

                leaves = execution.leafTasks();
            }

            default -> throw new IllegalStateException(
                "Unknown processing mode"
            );
        }

        double milliseconds = Math.max(
            1, System.nanoTime() - start
        ) / 1_000_000.0;
        long heapAfter = usedHeap();

        return new TimedExecution(
            result,
            new Measurement(
                mode,
                run,
                workers,
                milliseconds,
                steals,
                leaves,
                heapBefore,
                heapAfter
            )
        );
    }

    private static long usedHeap() {
        Runtime runtime = Runtime.getRuntime();
        return runtime.totalMemory() - runtime.freeMemory();
    }
}
