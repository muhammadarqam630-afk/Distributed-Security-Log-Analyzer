package com.dsla.benchmark.phase6;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class DistributedMetricsTest {
 @Test void speedup(){assertEquals(2,DistributedMetrics.speedup(100,50),1e-9);}
 @Test void efficiency(){assertEquals(50,DistributedMetrics.efficiency(2,4),1e-9);}
 @Test void throughput(){assertEquals(2000,DistributedMetrics.recordsPerSecond(100,50),1e-9);}
 @Test void residual(){assertEquals(20,DistributedMetrics.residualMs(50,30),1e-9);}
 @Test void imbalance(){assertEquals(1.5,DistributedMetrics.imbalance(new double[]{10,30}),1e-9);}
 @Test void rejectsInvalid(){assertThrows(IllegalArgumentException.class,()->DistributedMetrics.residualMs(10,11));}
}
