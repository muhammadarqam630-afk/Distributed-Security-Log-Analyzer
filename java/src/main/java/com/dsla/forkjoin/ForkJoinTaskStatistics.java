
package com.dsla.forkjoin;

import java.util.Map;
import java.util.HashMap;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;

public final class ForkJoinTaskStatistics {

    private final LongAdder totalTasks =
            new LongAdder();

    private final LongAdder leafTasks =
            new LongAdder();

    private final LongAdder splitTasks =
            new LongAdder();

    private final LongAdder processedRecords =
            new LongAdder();

    private final AtomicInteger maximumDepth =
            new AtomicInteger();

    private final AtomicInteger minimumLeafSize =
            new AtomicInteger(Integer.MAX_VALUE);

    private final AtomicInteger maximumLeafSize =
            new AtomicInteger();

    private final ConcurrentHashMap<String, LongAdder>
            recordsByWorker = new ConcurrentHashMap<>();

    private final ConcurrentHashMap<String, LongAdder>
            leavesByWorker = new ConcurrentHashMap<>();

    public void recordTask(int depth) {

        if (depth < 0) {

            throw new IllegalArgumentException(
                    "Depth cannot be negative"
            );
        }

        totalTasks.increment();

        maximumDepth.accumulateAndGet(
                depth,
                Math::max
        );
    }

    public void recordSplit() {

        splitTasks.increment();
    }

    public void recordLeaf(int records) {

        if (records < 0) {

            throw new IllegalArgumentException(
                    "Record count cannot be negative"
            );
        }

        leafTasks.increment();

        processedRecords.add(records);

        minimumLeafSize.accumulateAndGet(
                records,
                Math::min
        );

        maximumLeafSize.accumulateAndGet(
                records,
                Math::max
        );

        String worker =
                Thread.currentThread().getName();

        recordsByWorker
                .computeIfAbsent(
                        worker,
                        key -> new LongAdder()
                )
                .add(records);

        leavesByWorker
                .computeIfAbsent(
                        worker,
                        key -> new LongAdder()
                )
                .increment();
    }

    private Map<String, Long> copyCounters(
            Map<String, LongAdder> source) {

        Map<String, Long> result =
                new HashMap<>();

        source.forEach(
                (key, value) ->
                        result.put(key, value.sum())
        );

        return Map.copyOf(result);
    }

    public Snapshot snapshot() {

        long leaves = leafTasks.sum();

        return new Snapshot(
                totalTasks.sum(),
                leaves,
                splitTasks.sum(),
                processedRecords.sum(),
                maximumDepth.get(),
                leaves == 0
                        ? 0
                        : minimumLeafSize.get(),
                maximumLeafSize.get(),
                copyCounters(recordsByWorker),
                copyCounters(leavesByWorker)
        );
    }

    public record Snapshot(
            long totalTasks,
            long leafTasks,
            long splitTasks,
            long processedRecords,
            int maximumDepth,
            int minimumLeafSize,
            int maximumLeafSize,
            Map<String, Long> recordsByWorker,
            Map<String, Long> leavesByWorker) {

        public Snapshot {

            recordsByWorker =
                    Map.copyOf(recordsByWorker);

            leavesByWorker =
                    Map.copyOf(leavesByWorker);
        }

        public int participatingWorkers() {

            return leavesByWorker.size();
        }

        public double averageLeafSize() {

            return leafTasks == 0
                    ? 0.0
                    : (double) processedRecords
                            / leafTasks;
        }

        public boolean isConsistent() {

            long workerRecords =
                    recordsByWorker.values()
                            .stream()
                            .mapToLong(Long::longValue)
                            .sum();

            long workerLeaves =
                    leavesByWorker.values()
                            .stream()
                            .mapToLong(Long::longValue)
                            .sum();

            return totalTasks == leafTasks + splitTasks

                    && (totalTasks == 0
                        || leafTasks == splitTasks + 1)

                    && processedRecords == workerRecords

                    && leafTasks == workerLeaves;
        }
    }
}
