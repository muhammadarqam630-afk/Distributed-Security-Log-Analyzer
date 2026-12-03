package com.dsla.benchmark;

import java.util.Objects;

public final class BenchmarkResult {

    private final String dataset;

    private final int records;

    private final String workerMode;

    private final int requestedThreads;

    private final int actualThreads;

    private final int warmupRuns;

    private final double[] sequentialTimes;

    private final double[] parallelTimes;

    private final boolean resultsMatch;

    public BenchmarkResult(
            String dataset,
            int records,
            String workerMode,
            int requestedThreads,
            int actualThreads,
            int warmupRuns,
            double[] sequentialTimes,
            double[] parallelTimes,
            boolean resultsMatch) {

        this.dataset = Objects.requireNonNull(dataset);

        this.workerMode =
                Objects.requireNonNull(workerMode);

        if (records < 1
                || requestedThreads < 1
                || actualThreads < 1
                || actualThreads > requestedThreads
                || actualThreads > records
                || warmupRuns < 0) {

            throw new IllegalArgumentException(
                "Invalid benchmark configuration"
            );
        }

        PerformanceMetrics.average(sequentialTimes);
        PerformanceMetrics.average(parallelTimes);

        if (sequentialTimes.length
                != parallelTimes.length) {

            throw new IllegalArgumentException(
                "Measurement counts must match"
            );
        }

        this.records = records;

        this.requestedThreads = requestedThreads;

        this.actualThreads = actualThreads;

        this.warmupRuns = warmupRuns;

        this.sequentialTimes =
                sequentialTimes.clone();

        this.parallelTimes =
                parallelTimes.clone();

        this.resultsMatch = resultsMatch;
    }

    public String getDataset() {
        return dataset;
    }

    public int getRecords() {
        return records;
    }

    public String getWorkerMode() {
        return workerMode;
    }

    public int getRequestedThreads() {
        return requestedThreads;
    }

    public int getActualThreads() {
        return actualThreads;
    }

    public int getWarmupRuns() {
        return warmupRuns;
    }

    public int getMeasuredRuns() {
        return sequentialTimes.length;
    }

    public double[] getSequentialTimes() {
        return sequentialTimes.clone();
    }

    public double[] getParallelTimes() {
        return parallelTimes.clone();
    }

    public boolean isResultsMatch() {
        return resultsMatch;
    }

    public double getSequentialAverage() {

        return PerformanceMetrics.average(
            sequentialTimes
        );
    }

    public double getParallelAverage() {

        return PerformanceMetrics.average(
            parallelTimes
        );
    }

    public double getSequentialMedian() {

        return PerformanceMetrics.median(
            sequentialTimes
        );
    }

    public double getParallelMedian() {

        return PerformanceMetrics.median(
            parallelTimes
        );
    }

    public double getSequentialDeviation() {

        return PerformanceMetrics.standardDeviation(
            sequentialTimes
        );
    }

    public double getParallelDeviation() {

        return PerformanceMetrics.standardDeviation(
            parallelTimes
        );
    }

    public double getSpeedup() {

        return PerformanceMetrics.speedup(
            getSequentialMedian(),
            getParallelMedian()
        );
    }

    public double getEfficiency() {

        return PerformanceMetrics.efficiency(
            getSequentialMedian(),
            getParallelMedian(),
            actualThreads
        );
    }

    public double getTimeReduction() {

        return PerformanceMetrics.timeReduction(
            getSequentialMedian(),
            getParallelMedian()
        );
    }

    public double getOverhead() {

        return PerformanceMetrics.overhead(
            getSequentialMedian(),
            getParallelMedian(),
            actualThreads
        );
    }

    public double getSequentialThroughput() {

        return PerformanceMetrics.throughput(
            records,
            getSequentialMedian()
        );
    }

    public double getParallelThroughput() {

        return PerformanceMetrics.throughput(
            records,
            getParallelMedian()
        );
    }
}