package com.dsla.benchmark;

public final class PerformanceMetrics {

    private PerformanceMetrics() {
    }

    private static void validateTime(double time) {

        if (!Double.isFinite(time) || time <= 0) {
            throw new IllegalArgumentException(
                "Execution time must be positive and finite"
            );
        }
    }

    private static void validateWorkers(int workers) {

        if (workers < 1) {
            throw new IllegalArgumentException(
                "Worker count must be positive"
            );
        }
    }

    public static double speedup(
            double sequentialTime,
            double parallelTime) {

        validateTime(sequentialTime);
        validateTime(parallelTime);

        return sequentialTime / parallelTime;
    }

    public static double efficiency(
            double sequentialTime,
            double parallelTime,
            int workers) {

        validateWorkers(workers);

        return speedup(
            sequentialTime,
            parallelTime
        ) / workers * 100.0;
    }

    public static double timeReduction(
            double sequentialTime,
            double parallelTime) {

        validateTime(sequentialTime);
        validateTime(parallelTime);

        return (
            1.0 - parallelTime / sequentialTime
        ) * 100.0;
    }

    public static double overhead(
            double sequentialTime,
            double parallelTime,
            int workers) {

        validateTime(sequentialTime);
        validateTime(parallelTime);
        validateWorkers(workers);

        return workers * parallelTime
                - sequentialTime;
    }

    public static double throughput(
            long records,
            double executionTimeMillis) {

        validateTime(executionTimeMillis);

        if (records < 0) {
            throw new IllegalArgumentException(
                "Record count cannot be negative"
            );
        }

        return records * 1000.0
                / executionTimeMillis;
    }

    public static double average(double[] values) {

        validateMeasurements(values);

        // Scale before summing so finite inputs cannot overflow their mean.
        double scale = java.util.Arrays.stream(values).max().orElseThrow();
        double scaledTotal = 0;
        for (double value : values) {
            scaledTotal += value / scale;
        }
        return scale * Math.min(1.0, scaledTotal / values.length);
    }

    public static double median(double[] values) {

        validateMeasurements(values);

        double[] sorted = values.clone();

        java.util.Arrays.sort(sorted);

        int middle = sorted.length / 2;

        if (sorted.length % 2 == 0) {

            return sorted[middle - 1] / 2.0
                    + sorted[middle] / 2.0;
        }

        return sorted[middle];
    }

    public static double standardDeviation(
            double[] values) {

        double mean = average(values);
        double scale = java.util.Arrays.stream(values).max().orElseThrow();
        double sum = 0;
        for (double value : values) {
            double difference = (value - mean) / scale;
            sum += difference * difference;
        }
        return scale * Math.sqrt(Math.min(1.0, sum / values.length));
    }

    private static void validateMeasurements(
            double[] values) {

        if (values == null || values.length == 0) {

            throw new IllegalArgumentException(
                "Measurements cannot be empty"
            );
        }

        for (double value : values) {
            validateTime(value);
        }
    }
}