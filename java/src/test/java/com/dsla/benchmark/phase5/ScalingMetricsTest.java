package com.dsla.benchmark.phase5;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ScalingMetricsTest {

    private static final double EPS = 0.000001;

    @Test
    void calculatesSpeedup() {
        assertEquals(2.5,
            ScalingMetrics.speedup(100, 40), EPS);
    }

    @Test
    void calculatesEfficiency() {
        assertEquals(62.5,
            ScalingMetrics.efficiency(2.5, 4), EPS);
    }

    @Test
    void calculatesOverhead() {
        assertEquals(60,
            ScalingMetrics.overhead(100, 40, 4), EPS);
    }

    @Test
    void calculatesThroughput() {
        assertEquals(25000,
            ScalingMetrics.throughput(1000, 40), EPS);
    }

    @Test
    void calculatesAmdahlForFourWorkers() {
        assertEquals(2.5,
            ScalingMetrics.amdahl(0.2, 4), EPS);
    }

    @Test
    void calculatesAmdahlForEightWorkers() {
        assertEquals(10.0 / 3.0,
            ScalingMetrics.amdahl(0.2, 8), EPS);
    }

    @Test
    void calculatesKarpFlatt() {
        assertEquals(0.2,
            ScalingMetrics.karpFlatt(2.5, 4), EPS);
    }

    @Test
    void oneWorkerKarpFlattIsUndefined() {
        assertTrue(Double.isNaN(
            ScalingMetrics.karpFlatt(1, 1)
        ));
    }

    @Test
    void preservesNegativeExperimentalFraction() {
        assertTrue(
            ScalingMetrics.karpFlatt(5, 4) < 0
        );
    }

    @Test
    void calculatesOddAndEvenMedians() {
        assertEquals(20,
            ScalingMetrics.median(
                new double[]{30, 10, 20}
            ), EPS);

        assertEquals(25,
            ScalingMetrics.median(
                new double[]{40, 10, 30, 20}
            ), EPS);
    }

    @Test
    void calculatesPopulationDeviation() {
        assertEquals(5,
            ScalingMetrics.standardDeviation(
                new double[]{10, 20}
            ), EPS);
    }

    @Test
    void rejectsInvalidParameters() {

        assertThrows(
            IllegalArgumentException.class,
            () -> ScalingMetrics.speedup(100, 0)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> ScalingMetrics.amdahl(1.2, 4)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> ScalingMetrics.efficiency(2, 0)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> ScalingMetrics.median(new double[]{})
        );
    }
}