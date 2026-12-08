package com.dsla.benchmark.phase6;
public final class DistributedMetrics {
    private static void positive(double v){if(!Double.isFinite(v)||v<=0)throw new IllegalArgumentException("Expected positive value");}
    public static double speedup(double baselineMs,double distributedMs){positive(baselineMs);positive(distributedMs);return baselineMs/distributedMs;}
    public static double efficiency(double speedup,int units){positive(speedup);if(units<1)throw new IllegalArgumentException("Invalid units");return 100*speedup/units;}
    public static double recordsPerSecond(int records,double ms){positive(ms);if(records<0)throw new IllegalArgumentException("Invalid records");return records*1000.0/ms;}
    public static double residualMs(double elapsedMs,double longestWorkerComputeMs){positive(elapsedMs);if(!Double.isFinite(longestWorkerComputeMs)||longestWorkerComputeMs<0||longestWorkerComputeMs>elapsedMs)throw new IllegalArgumentException("Invalid compute duration");return elapsedMs-longestWorkerComputeMs;}
    public static double imbalance(double[] computeMs){if(computeMs.length==0)throw new IllegalArgumentException("No workers");double total=0,max=0;for(double ms:computeMs){positive(ms);total+=ms;max=Math.max(max,ms);}return max/(total/computeMs.length);}
}
