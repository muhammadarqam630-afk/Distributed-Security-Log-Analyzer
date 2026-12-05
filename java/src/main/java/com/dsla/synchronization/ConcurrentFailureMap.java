package com.dsla.synchronization;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ConcurrentFailureMap {

    private final ConcurrentHashMap<String, Integer>
            counts = new ConcurrentHashMap<>();

    public void recordFailure(String key) {

        counts.merge(key, 1, Integer::sum);
    }

    public int getCount(String key) {

        return counts.getOrDefault(key, 0);
    }

    public Map<String, Integer> snapshot() {

        return Map.copyOf(counts);
    }
}