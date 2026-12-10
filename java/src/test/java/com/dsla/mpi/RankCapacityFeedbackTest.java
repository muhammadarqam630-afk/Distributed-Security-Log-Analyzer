package com.dsla.mpi;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RankCapacityFeedbackTest {
    @Test
    void givesAConsistentlyFasterRankMoreWorkAndPreservesUnobservedRanks() {
        double[] current = {1, 1, 1};
        var next = RankCapacityFeedback.update(current, new long[]{100, 100, 0}, new long[]{1000, 2000, 0});

        assertTrue(next[0] > 1);
        assertTrue(next[1] < 1);
        assertEquals(1, next[2]);
        assertArrayEquals(new double[]{1, 1, 1}, current);
    }

    @Test
    void leavesThePolicyUnchangedWithoutUsableTimings() {
        assertArrayEquals(new double[]{1, 2},
                RankCapacityFeedback.update(new double[]{1, 2}, new long[]{100, 0}, new long[]{0, 10}));
    }

    @Test
    void rejectsInvalidInputsAndBoundsTheEffectOfAnOutlier() {
        assertThrows(IllegalArgumentException.class, () ->
                RankCapacityFeedback.update(new double[]{Double.NaN}, new long[]{100}, new long[]{1}));
        var next = RankCapacityFeedback.update(new double[]{1, 1},
                new long[]{10_000, 1}, new long[]{1, 10_000});
        assertTrue(next[0] <= 4);
        assertTrue(next[1] >= 0.25);
    }
}
