package com.dsla.benchmark.profile;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProcessCpuTest {
    @Test
    void distinguishesUnavailableReadingsFromZeroAndNormalizesAcrossProcessors() {
        assertEquals(-1, ProcessCpu.delta(-1, 50));
        assertEquals(-1, ProcessCpu.delta(50, 49));
        assertEquals(0, ProcessCpu.delta(50, 50));
        assertEquals(50.0, ProcessCpu.utilizationPercent(400, 200, 4));
        assertTrue(Double.isNaN(ProcessCpu.utilizationPercent(-1, 200, 4)));
    }
}
