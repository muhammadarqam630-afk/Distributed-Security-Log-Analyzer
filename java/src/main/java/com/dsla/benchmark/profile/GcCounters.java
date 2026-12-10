package com.dsla.benchmark.profile;

import java.lang.management.ManagementFactory;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

record GcCounters(long collections, long collectionMillis) {
    static Map<String, GcCounters> sample() {
        var collectors = new TreeMap<String, GcCounters>();
        for (var bean : ManagementFactory.getGarbageCollectorMXBeans()) {
            collectors.put(bean.getName(), new GcCounters(bean.getCollectionCount(), bean.getCollectionTime()));
        }
        return collectors;
    }

    static Map<String, GcCounters> delta(Map<String, GcCounters> before, Map<String, GcCounters> after) {
        var output = new LinkedHashMap<String, GcCounters>();
        new TreeMap<>(after).forEach((name, now) -> {
            var was = before.getOrDefault(name, new GcCounters(-1, -1));
            output.put(name, new GcCounters(difference(was.collections, now.collections),
                    difference(was.collectionMillis, now.collectionMillis)));
        });
        return output;
    }

    private static long difference(long before, long after) {
        return before < 0 || after < before ? -1 : after - before;
    }
}
