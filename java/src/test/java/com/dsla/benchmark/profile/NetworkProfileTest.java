package com.dsla.benchmark.profile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(15)
class NetworkProfileTest {
    @Test
    void recordsLatencyAndPayloadThroughputForEachLoopbackSize() throws Exception {
        var samples = NetworkProfileMain.loopback(1, 2);
        assertEquals(8, samples.size());
        assertEquals(4, samples.stream().map(row -> row.bytes()).distinct().count());
        assertTrue(samples.stream().allMatch(row -> row.rttMs() > 0 && row.roundTripPayloadMbps() > 0));
    }
}
