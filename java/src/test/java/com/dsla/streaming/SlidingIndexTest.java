package com.dsla.streaming;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SlidingIndexTest {
    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 10, 0, 0);

    @Test
    void retainsExactBoundaryAndExpiresCountsAndDistinctValuesTogether() {
        var index = new SlidingIndex<String, String>(Duration.ofSeconds(10), 10);
        index.add(START, "source", "a");
        index.add(START.plusSeconds(1), "source", "a");
        index.add(START.plusSeconds(2), "source", "b");
        index.advance(START.plusSeconds(10));
        assertEquals(2, index.count("source", "a"));
        index.advance(START.plusSeconds(11));
        assertEquals(1, index.count("source", "a"));
        assertEquals(2, index.distinct("source"));
        index.advance(START.plusSeconds(13));
        assertEquals(0, index.distinct("source"));
        assertEquals(0, index.capacityEvictions());
    }

    @Test
    void evictsOldestObservationAtCapacity() {
        var index = new SlidingIndex<String, String>(Duration.ofMinutes(1), 2);
        index.add(START, "old", "a");
        index.add(START, "recent", "b");
        index.add(START, "recent", "c");
        assertEquals(0, index.distinct("old"));
        assertEquals(2, index.distinct("recent"));
        assertEquals(1, index.capacityEvictions());
    }
}
