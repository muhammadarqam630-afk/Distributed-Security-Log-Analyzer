package com.dsla.mpi;

import java.util.Objects;

/** Smooths observed record throughput into bounded relative capacities for the next run. */
public final class RankCapacityFeedback {
    private static final double MIN_CAPACITY = 0.25;
    private static final double MAX_CAPACITY = 4.0;
    private static final double OBSERVATION_WEIGHT = 0.35;

    private RankCapacityFeedback() {}

    public static double[] update(double[] current, long[] records, long[] computeNanos) {
        Objects.requireNonNull(current, "Current rank weights");
        if (current.length == 0 || records.length != current.length || computeNanos.length != current.length) {
            throw new IllegalArgumentException("Expected one workload observation per rank");
        }

        double[] rate = new double[current.length];
        double total = 0;
        int measured = 0;
        for (int rank = 0; rank < current.length; rank++) {
            if (!Double.isFinite(current[rank]) || current[rank] <= 0 || records[rank] < 0 || computeNanos[rank] < 0) {
                throw new IllegalArgumentException("Invalid rank weight or workload observation");
            }
            if (records[rank] > 0 && computeNanos[rank] > 0) {
                rate[rank] = (double) records[rank] / computeNanos[rank];
                total += rate[rank];
                measured++;
            }
        }

        double[] next = current.clone();
        if (measured == 0) {
            return next;
        }
        double mean = total / measured;
        for (int rank = 0; rank < next.length; rank++) {
            if (rate[rank] > 0) {
                double observed = Math.max(MIN_CAPACITY, Math.min(MAX_CAPACITY, rate[rank] / mean));
                next[rank] = current[rank] * (1 - OBSERVATION_WEIGHT) + observed * OBSERVATION_WEIGHT;
            }
        }
        return next;
    }
}
