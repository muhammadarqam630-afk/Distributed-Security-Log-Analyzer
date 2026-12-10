package com.dsla.benchmark.profile;

import org.junit.jupiter.api.Test;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class HeapSamplerTest {
    @Test
    void includesAnInFlightPeakAndTheFinalReading() throws Exception {
        var calls = new AtomicInteger();
        var sampled = new CountDownLatch(1);
        try (var sampler = new HeapSampler(1, () -> {
            if (calls.incrementAndGet() == 1) {
                return new JvmMemory(5, 100, 100, 7);
            }
            sampled.countDown();
            return new JvmMemory(90, 100, 100, 10);
        })) {
            assertTrue(sampled.await(3, TimeUnit.SECONDS));
            var peak = sampler.finish(new JvmMemory(20, 100, 100, 30));
            assertEquals(90, peak.heapUsedBytes());
            assertEquals(30, peak.nonHeapUsedBytes());
            assertTrue(peak.samples() >= 3);
        }
    }
}
