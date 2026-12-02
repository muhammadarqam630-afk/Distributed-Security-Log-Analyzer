package com.dsla.benchmark;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PerformanceMetricsTest {

    private static final double DELTA = 0.000001;

    @Test
    void calculatesSpeedup() {

        assertEquals(
            4.0,
            PerformanceMetrics.speedup(100, 25),
            DELTA
        );
    }

    @Test
    void calculatesEfficiency() {

        assertEquals(
            75.0,
            PerformanceMetrics.efficiency(90, 30, 4),
            DELTA
        );
    }

    @Test
    void calculatesTimeReduction() {

        assertEquals(
            60.0,
            PerformanceMetrics.timeReduction(100, 40),
            DELTA
        );
    }

    @Test
    void reportsNegativeReductionForSlowdown() {

        assertEquals(
            -50.0,
            PerformanceMetrics.timeReduction(100, 150),
            DELTA
        );
    }

    @Test
    void calculatesOverhead() {

        assertEquals(
            20.0,
            PerformanceMetrics.overhead(100, 30, 4),
            DELTA
        );
    }

    @Test
    void calculatesThroughput() {

        assertEquals(
            10000.0,
            PerformanceMetrics.throughput(1000, 100),
            DELTA
        );
    }

    @Test
    void calculatesAverageAndMedian() {

        double[] measurements =
                {10, 20, 30, 40, 100};

        assertEquals(
            40.0,
            PerformanceMetrics.average(measurements),
            DELTA
        );

        assertEquals(
            30.0,
            PerformanceMetrics.median(measurements),
            DELTA
        );

        assertEquals(
            25.0,
            PerformanceMetrics.median(
                new double[]{10, 20, 30, 40}
            ),
            DELTA
        );
    }

    @Test
    void calculatesStandardDeviation() {

        assertEquals(
            5.0,
            PerformanceMetrics.standardDeviation(
                new double[]{10, 20}
            ),
            DELTA
        );
    }

    @Test
    void rejectsInvalidTimesAndWorkerCounts() {

        assertThrows(
            IllegalArgumentException.class,
            () -> PerformanceMetrics.speedup(100, 0)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> PerformanceMetrics.speedup(
                Double.NaN, 10
            )
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> PerformanceMetrics.efficiency(
                100, 25, 0
            )
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> PerformanceMetrics.median(
                new double[]{}
            )
        );
    }
}