package com.dsla.benchmark.phase5;

import java.util.Arrays;

public final class ScalingMetrics {

    private ScalingMetrics() {
    }

    private static void positive(double value) {

        if (!Double.isFinite(value) || value <= 0) {
            throw new IllegalArgumentException(
                "Value must be finite and positive"
            );
        }
    }

    private static void workers(int p) {

        if (p < 1) {
            throw new IllegalArgumentException(
                "Worker count must be positive"
            );
        }
    }

    public static double speedup(
            double sequentialMs,
            double parallelMs) {

        positive(sequentialMs);
        positive(parallelMs);

        return sequentialMs / parallelMs;
    }

    public static double efficiency(
            double speedup,
            int p) {

        positive(speedup);
        workers(p);

        return 100.0 * speedup / p;
    }

    public static double overhead(
            double sequentialMs,
            double parallelMs,
            int p) {

        positive(sequentialMs);
        positive(parallelMs);
        workers(p);

        return p * parallelMs - sequentialMs;
    }

    public static double throughput(
            long records,
            double milliseconds) {

        positive(milliseconds);

        if (records < 0) {
            throw new IllegalArgumentException(
                "Record count cannot be negative"
            );
        }

        return records * 1000.0 / milliseconds;
    }

    public static double amdahl(
            double serialFraction,
            int p) {

        workers(p);

        if (!Double.isFinite(serialFraction)
                || serialFraction < 0
                || serialFraction > 1) {

            throw new IllegalArgumentException(
                "Serial fraction must be between 0 and 1"
            );
        }

        return 1.0 /
            (serialFraction +
             (1.0 - serialFraction) / p);
    }

    public static double karpFlatt(
            double speedup,
            int p) {

        positive(speedup);
        workers(p);

        if (p == 1) {
            return Double.NaN;
        }

        return (1.0 / speedup - 1.0 / p)
                / (1.0 - 1.0 / p);
    }

    public static double median(double[] values) {

        if (values.length == 0) {
            throw new IllegalArgumentException(
                "No measurements supplied"
            );
        }

        double[] copy = values.clone();

        for (double value : copy) {
            positive(value);
        }

        Arrays.sort(copy);

        int middle = copy.length / 2;

        if (copy.length % 2 == 1) {
            return copy[middle];
        }

        return copy[middle - 1] / 2.0
             + copy[middle] / 2.0;
    }

    public static double standardDeviation(
            double[] values) {

        if (values.length == 0) {
            throw new IllegalArgumentException(
                "No measurements supplied"
            );
        }

        for (double value : values) {
            positive(value);
        }

        double mean = Arrays.stream(values)
                .average()
                .orElseThrow();

        double variance = Arrays.stream(values)
                .map(value -> {
                    double difference = value - mean;
                    return difference * difference;
                })
                .average()
                .orElseThrow();

        return Math.sqrt(variance);
    }
}