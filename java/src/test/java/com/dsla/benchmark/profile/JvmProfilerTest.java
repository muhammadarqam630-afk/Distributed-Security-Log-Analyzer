package com.dsla.benchmark.profile;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JvmProfilerTest {
    @Test
    void returnsTheMeasuredOperationResultAndEndpoints() throws Exception {
        var reading = JvmProfiler.measure(() -> 42, 10);
        assertEquals(42, reading.value());
        assertTrue(reading.wallNanos() > 0);
        assertTrue(reading.peak().samples() >= 2);
        assertTrue(reading.peak().heapUsedBytes() >= reading.after().heapUsedBytes());
    }
}
