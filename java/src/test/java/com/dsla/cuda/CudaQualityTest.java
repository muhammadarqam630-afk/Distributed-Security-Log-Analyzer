package com.dsla.cuda;
import org.junit.jupiter.api.Test;
class CudaQualityTest {
    @Test void validNativeResponse() throws Exception { CudaQualityChecks.positive(); }
    @Test void rejectsCorruptNativeResponses() throws Exception { CudaQualityChecks.negative(); }
}
