package com.dsla.benchmark.phase5;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

public final class WorkStealingExperiment {

    public enum Workload {
        UNIFORM,
        SKEWED
    }

    public record Result(
            Workload workload,
            int elements,
            int parallelism,
            int threshold,
            double milliseconds,
            long steals,
            long leafTasks,
            int participatingWorkers,
            long checksum) {
    }

    private static long calculate(
            int position,
            Workload workload) {

        int repetitions = 100;

        if (workload == Workload.SKEWED
                && position % 128 < 16) {

            repetitions = 1000;
        }

        long value = position + 1L;

        for (int i = 0; i < repetitions; i++) {

            value ^= value << 13;
            value ^= value >>> 7;
            value ^= value << 17;
        }

        return value;
    }

    public long sequentialChecksum(
            int elements,
            Workload workload) {

        long checksum = 0;

        for (int i = 0; i < elements; i++) {

            checksum += calculate(i, workload);
        }

        return checksum;
    }

    private static final class Task
            extends RecursiveTask<Long> {

        private final int start;
        private final int end;
        private final int threshold;
        private final Workload workload;

        private final LongAdder leaves;

        private final ConcurrentHashMap<String, LongAdder>
                workerCounts;

        private Task(
                int start,
                int end,
                int threshold,
                Workload workload,
                LongAdder leaves,
                ConcurrentHashMap<String, LongAdder>
                        workerCounts) {

            this.start = start;
            this.end = end;
            this.threshold = threshold;
            this.workload = workload;
            this.leaves = leaves;
            this.workerCounts = workerCounts;
        }

        @Override
        protected Long compute() {

            if (end - start <= threshold) {

                leaves.increment();

                workerCounts.computeIfAbsent(
                    Thread.currentThread().getName(),
                    key -> new LongAdder()
                ).increment();

                long sum = 0;

                for (int i = start; i < end; i++) {

                    sum += calculate(i, workload);
                }

                return sum;
            }

            int middle = start + (end - start) / 2;

            Task left = new Task(
                start, middle, threshold,
                workload, leaves, workerCounts
            );

            Task right = new Task(
                middle, end, threshold,
                workload, leaves, workerCounts
            );

            left.fork();

            long rightResult = right.compute();

            return left.join() + rightResult;
        }
    }

    public Result run(
            int elements,
            int parallelism,
            int threshold,
            Workload workload)
            throws InterruptedException {

        if (elements < 1
                || parallelism < 1
                || threshold < 1
                || workload == null) {

            throw new IllegalArgumentException(
                "Invalid work-stealing configuration"
            );
        }

        LongAdder leaves = new LongAdder();

        var workerCounts =
            new ConcurrentHashMap<String, LongAdder>();

        long start = System.nanoTime();

        ForkJoinPool pool =
                new ForkJoinPool(parallelism);

        long checksum;
        long steals;

        try {

            checksum = pool.invoke(
                new Task(
                    0, elements, threshold,
                    workload, leaves, workerCounts
                )
            );

        } finally {

            pool.shutdown();

            try {

                if (!pool.awaitTermination(
                        60, TimeUnit.SECONDS)) {

                    pool.shutdownNow();

                    throw new IllegalStateException(
                        "ForkJoinPool did not terminate"
                    );
                }

            } catch (InterruptedException e) {

                pool.shutdownNow();

                Thread.currentThread().interrupt();

                throw e;
            }
        }

        steals = pool.getStealCount();

        double milliseconds = Math.max(
            1, System.nanoTime() - start
        ) / 1_000_000.0;

        return new Result(
            workload,
            elements,
            parallelism,
            threshold,
            milliseconds,
            steals,
            leaves.sum(),
            workerCounts.size(),
            checksum
        );
    }

    public void export(
            List<Result> results,
            Path output)
            throws IOException {

        Files.createDirectories(output);

        StringBuilder csv = new StringBuilder(
            "workload,elements,parallelism,threshold,"
            + "run,time_ms,steals,leaf_tasks,"
            + "participating_workers,checksum\n"
        );

        var counters =
            new java.util.HashMap<String, Integer>();

        for (Result result : results) {

            String key = result.workload() + "-"
                + result.parallelism() + "-"
                + result.threshold();

            int run = counters.merge(
                key, 1, Integer::sum
            );

            csv.append(String.format(
                Locale.ROOT,

                "%s,%d,%d,%d,%d,%.6f,%d,%d,%d,%d%n",

                result.workload(),
                result.elements(),
                result.parallelism(),
                result.threshold(),
                run,
                result.milliseconds(),
                result.steals(),
                result.leafTasks(),
                result.participatingWorkers(),
                result.checksum()
            ));
        }

        Files.writeString(
            output.resolve("work-stealing-raw.csv"),
            csv.toString()
        );
    }

    public static void main(String[] args)
            throws Exception {

        if (args.length != 4) {

            throw new IllegalArgumentException(
                "Usage: WorkStealingExperiment "
                + "<output> <elements> <warmups> <runs>"
            );
        }

        Path output = Path.of(args[0]);

        int elements = Integer.parseInt(args[1]);

        int warmups = Integer.parseInt(args[2]);

        int runs = Integer.parseInt(args[3]);

        if (elements < 1 || warmups < 0 || runs < 1) {

            throw new IllegalArgumentException(
                "Invalid experiment settings"
            );
        }

        WorkStealingExperiment experiment =
                new WorkStealingExperiment();

        List<Result> measured = new ArrayList<>();

        for (Workload workload : Workload.values()) {

            long expected =
                experiment.sequentialChecksum(
                    elements, workload
                );

            for (int p : new int[]{1, 2, 4, 8}) {

                for (int threshold :
                        new int[]{64, 512, 4096}) {

                    for (int run = -warmups;
                            run < runs; run++) {

                        Result result = experiment.run(
                            elements,
                            p,
                            threshold,
                            workload
                        );

                        if (result.checksum()
                                != expected) {

                            throw new IllegalStateException(
                                "Workload checksum mismatch"
                            );
                        }

                        if (run >= 0) {
                            measured.add(result);
                        }
                    }

                    System.out.printf(
                        "%s | p=%d | threshold=%d "
                        + "| validation=PASS%n",

                        workload, p, threshold
                    );
                }
            }
        }

        experiment.export(measured, output);

        System.out.println(
            "Measured work-stealing runs: "
            + measured.size()
        );
    }
}