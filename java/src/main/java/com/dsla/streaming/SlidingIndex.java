package com.dsla.streaming;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/** Bounded timestamp-ordered observations and their per-key counts. */
final class SlidingIndex<K, V> {
    private record Observation<K, V>(LocalDateTime at, K key, V value, Map<V, Integer> counts) {}
    private final ArrayDeque<Observation<K, V>> observations = new ArrayDeque<>();
    private final Map<K, Map<V, Integer>> index = new HashMap<>();
    private final Duration window;
    private final int capacity;
    private long capacityEvictions;

    SlidingIndex(Duration window, int capacity) {
        if (window.isNegative() || window.isZero() || capacity < 1) {
            throw new IllegalArgumentException("Window and capacity must be positive");
        }
        this.window = window;
        this.capacity = capacity;
    }

    void advance(LocalDateTime now) {
        while (!observations.isEmpty()
                && Duration.between(observations.getFirst().at(), now).compareTo(window) > 0) {
            removeOldest();
        }
    }

    void add(LocalDateTime at, K key, V value) {
        if (observations.size() == capacity) {
            if (removeOldest()) {
                capacityEvictions++;
            }
        }
        var counts = index.computeIfAbsent(key, ignored -> new HashMap<>());
        observations.addLast(new Observation<>(at, key, value, counts));
        counts.merge(value, 1, Integer::sum);
    }

    int count(K key, V value) {
        var counts = index.get(key);
        return counts == null ? 0 : counts.getOrDefault(value, 0);
    }

    int distinct(K key) {
        var counts = index.get(key);
        return counts == null ? 0 : counts.size();
    }

    long capacityEvictions() {
        return capacityEvictions;
    }

    void clear(K key) {
        index.remove(key);
    }

    private boolean removeOldest() {
        var old = observations.removeFirst();
        var counts = index.get(old.key());
        if (counts != old.counts()) {
            return false;
        }
        counts.computeIfPresent(old.value(), (ignored, count) -> count == 1 ? null : count - 1);
        if (counts.isEmpty()) {
            index.remove(old.key());
        }
        return true;
    }
}
