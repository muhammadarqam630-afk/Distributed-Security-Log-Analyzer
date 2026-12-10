package com.dsla.benchmark.profile;

import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.assertEquals;

class GcCountersTest {
    @Test
    void computesCollectorDeltasWithoutChangingUnavailableValuesToZero() {
        var before = Map.of("young", new GcCounters(3, 12), "old", new GcCounters(-1, -1));
        var after = Map.of("young", new GcCounters(5, 23), "old", new GcCounters(-1, -1));
        assertEquals(Map.of("young", new GcCounters(2, 11), "old", new GcCounters(-1, -1)),
                GcCounters.delta(before, after));
    }
}
