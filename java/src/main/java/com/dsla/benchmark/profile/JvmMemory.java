package com.dsla.benchmark.profile;

import java.lang.management.ManagementFactory;

record JvmMemory(long heapUsedBytes, long heapCommittedBytes, long heapLimitBytes, long nonHeapUsedBytes) {
    static JvmMemory sample() {
        var memory = ManagementFactory.getMemoryMXBean();
        var heap = memory.getHeapMemoryUsage();
        return new JvmMemory(heap.getUsed(), heap.getCommitted(), heap.getMax(),
                memory.getNonHeapMemoryUsage().getUsed());
    }
}
