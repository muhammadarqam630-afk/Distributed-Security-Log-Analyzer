package com.dsla.benchmark.profile;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JvmMemoryTest {
    @Test
    void returnsPlatformHeapAndNonHeapMeasurements() {
        var memory = JvmMemory.sample();
        assertTrue(memory.heapUsedBytes() >= 0);
        assertTrue(memory.heapCommittedBytes() >= memory.heapUsedBytes());
        assertTrue(memory.heapLimitBytes() == -1 || memory.heapLimitBytes() >= memory.heapCommittedBytes());
        assertTrue(memory.nonHeapUsedBytes() >= 0);
    }
}
