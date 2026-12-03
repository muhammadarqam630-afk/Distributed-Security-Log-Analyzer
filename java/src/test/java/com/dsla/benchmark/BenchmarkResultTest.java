package com.dsla.benchmark;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BenchmarkResultTest {

    @Test
    void derivesMetricsFromMedianTimes() {

        BenchmarkResult result =
                new BenchmarkResult(
                    "sample.csv",
                    1000,
                    "RUNNABLE",
                    4,
                    4,
                    2,
                    new double[]{90, 100, 110},
                    new double[]{20, 25, 30},
                    true
                );

        assertEquals(
            4.0,
            result.getSpeedup(),
            0.000001
        );

        assertEquals(
            100.0,
            result.getEfficiency(),
            0.000001
        );

        assertEquals(3, result.getMeasuredRuns());

        assertTrue(result.isResultsMatch());
    }

    @Test
    void efficiencyUsesActualWorkerCount() {

        BenchmarkResult result =
                new BenchmarkResult(
                    "sample.csv",
                    3,
                    "THREAD",
                    8,
                    3,
                    0,
                    new double[]{90},
                    new double[]{30},
                    true
                );

        assertEquals(
            100.0,
            result.getEfficiency(),
            0.000001
        );
    }

    @Test
    void measurementArraysAreDefensivelyCopied() {

        double[] sequential = {100};

        double[] parallel = {25};

        BenchmarkResult result =
                new BenchmarkResult(
                    "sample.csv",
                    100,
                    "RUNNABLE",
                    4,
                    4,
                    0,
                    sequential,
                    parallel,
                    true
                );

        sequential[0] = 500;

        result.getParallelTimes()[0] = 500;

        assertEquals(
            4.0,
            result.getSpeedup(),
            0.000001
        );
    }

    @Test
    void rejectsMismatchedMeasurementCounts() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new BenchmarkResult(
                "sample.csv",
                100,
                "RUNNABLE",
                4,
                4,
                0,
                new double[]{100, 110},
                new double[]{25},
                true
            )
        );
    }
}