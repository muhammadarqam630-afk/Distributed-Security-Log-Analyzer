package com.dsla.streaming;

import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.assertEquals;

class WindowOraclePropertiesTest {
    private record Event(long time, int key, int value) {}

    @Property(tries = 80, seed = "210104")
    void matchesABoundedListOracle(@ForAll long seed,
            @ForAll @IntRange(min = 1, max = 20) int capacity,
            @ForAll @IntRange(min = 1, max = 20) int window) {
        var random = new Random(seed);
        var index = new SlidingIndex<Integer, Integer>(Duration.ofSeconds(window), capacity);
        var retained = new ArrayList<Event>();
        var base = LocalDateTime.of(2026, 12, 10, 0, 0);
        long now = 0;
        long evicted = 0;
        for (int i = 0; i < 80; i++) {
            now += random.nextInt(4);
            long time = now;
            int key = random.nextInt(4);
            int value = random.nextInt(5);
            retained.removeIf(event -> time - event.time() > window);
            index.advance(base.plusSeconds(now));
            if (retained.size() == capacity) {
                retained.remove(0);
                evicted++;
            }
            retained.add(new Event(now, key, value));
            index.add(base.plusSeconds(now), key, value);
            assertEquals(retained.stream().filter(event -> event.key() == key).map(Event::value).distinct().count(),
                    index.distinct(key));
            assertEquals(retained.stream().filter(event -> event.key() == key && event.value() == value).count(),
                    index.count(key, value));
            assertEquals(evicted, index.capacityEvictions());
        }
    }
}
