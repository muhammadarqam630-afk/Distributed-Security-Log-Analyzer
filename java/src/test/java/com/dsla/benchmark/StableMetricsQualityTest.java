package com.dsla.benchmark;
import org.junit.jupiter.api.Test;
class StableMetricsQualityTest {
    @Test void largeMean() { StableMetricsQualityChecks.largeMean(); }
    @Test void largeDeviation() { StableMetricsQualityChecks.largeDeviation(); }
    @Test void ordinaryValues() { StableMetricsQualityChecks.ordinary(); }
}
