package com.dsla.benchmark.profile;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

final class HeapSampler implements AutoCloseable {
    record Peak(long heapUsedBytes, long nonHeapUsedBytes, long samples) {}

    private final Supplier<JvmMemory> readings;
    private final ScheduledExecutorService executor;
    private long peakHeap, peakNonHeap, samples;
    private boolean closed;

    HeapSampler(long intervalMillis, Supplier<JvmMemory> readings) {
        if (intervalMillis < 1) {
            throw new IllegalArgumentException("Memory sample interval must be positive");
        }
        this.readings = readings;
        executor = Executors.newSingleThreadScheduledExecutor(task -> {
            var thread = new Thread(task, "dsla-jvm-profiler");
            thread.setDaemon(true);
            return thread;
        });
        observe(readings.get());
        executor.scheduleWithFixedDelay(this::sample, intervalMillis, intervalMillis, TimeUnit.MILLISECONDS);
    }

    private synchronized void sample() {
        if (!closed) {
            observe(readings.get());
        }
    }

    synchronized Peak finish(JvmMemory last) {
        close();
        observe(last);
        return new Peak(peakHeap, peakNonHeap, samples);
    }

    private void observe(JvmMemory memory) {
        peakHeap = Math.max(peakHeap, memory.heapUsedBytes());
        peakNonHeap = Math.max(peakNonHeap, memory.nonHeapUsedBytes());
        samples++;
    }

    @Override
    public synchronized void close() {
        closed = true;
        executor.shutdownNow();
    }
}
