package com.dsla.benchmark.profile;

import com.sun.management.OperatingSystemMXBean;
import java.lang.management.ManagementFactory;

final class ProcessCpu {
    private ProcessCpu() {}

    static long now() {
        var bean = ManagementFactory.getOperatingSystemMXBean();
        return bean instanceof OperatingSystemMXBean operatingSystem ? operatingSystem.getProcessCpuTime() : -1;
    }

    static long delta(long before, long after) {
        return before < 0 || after < before ? -1 : after - before;
    }

    static double utilizationPercent(long cpuNanos, long wallNanos, int processors) {
        if (cpuNanos < 0 || wallNanos <= 0 || processors <= 0) {
            return Double.NaN;
        }
        return 100.0 * cpuNanos / wallNanos / processors;
    }
}
