package com.dsla.benchmark;
public final class StableMetricsQualityChecks {
    private static void near(double actual,double expected) {
        if(!Double.isFinite(actual) || Math.abs(actual/expected-1.0)>1e-12) throw new AssertionError(actual+" != "+expected);
    }
    public static void largeMean() { near(PerformanceMetrics.average(new double[]{Double.MAX_VALUE,Double.MAX_VALUE}),Double.MAX_VALUE); }
    public static void largeDeviation() { near(PerformanceMetrics.standardDeviation(new double[]{1e200,3e200}),1e200); }
    public static void ordinary() { near(PerformanceMetrics.average(new double[]{1,2,3}),2); near(PerformanceMetrics.standardDeviation(new double[]{1,2,3}),Math.sqrt(2.0/3)); }
    public static void main(String[] args) { largeMean();largeDeviation();ordinary();System.out.println("STABLE_METRICS_QUALITY_PASS"); }
}
