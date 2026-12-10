package com.dsla.benchmark.profile;

import java.util.Map;
import java.util.concurrent.Callable;

final class JvmProfiler {
    private JvmProfiler() {}

    record Reading<T>(T value, long wallNanos, long cpuNanos, double cpuUtilizationPercent,
                      JvmMemory before, JvmMemory after, HeapSampler.Peak peak,
                      Map<String, GcCounters> collectors) {}

    static <T> Reading<T> measure(Callable<T> operation, long samplingMillis) throws Exception {
        JvmMemory before = JvmMemory.sample();
        try (var sampler = new HeapSampler(samplingMillis, JvmMemory::sample)) {
            var gcBefore = GcCounters.sample();
            long cpuBefore = ProcessCpu.now();
            long start = System.nanoTime();
            T result = operation.call();
            long wall = Math.max(1, System.nanoTime() - start);
            long cpu = ProcessCpu.delta(cpuBefore, ProcessCpu.now());
            var gcAfter = GcCounters.sample();
            JvmMemory after = JvmMemory.sample();
            return new Reading<>(result, wall, cpu,
                    ProcessCpu.utilizationPercent(cpu, wall, Runtime.getRuntime().availableProcessors()),
                    before, after, sampler.finish(after), GcCounters.delta(gcBefore, gcAfter));
        }
    }
}
