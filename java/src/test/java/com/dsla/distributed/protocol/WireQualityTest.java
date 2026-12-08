package com.dsla.distributed.protocol;
import org.junit.jupiter.api.Test;
class WireQualityTest {
    @Test void allProcessingModes() throws Exception { WireQualityChecks.roundTrips(); }
    @Test void corruptAndTruncatedTasks() throws Exception { WireQualityChecks.corruptHeaders(); }
    @Test void truncatedResponses() throws Exception { WireQualityChecks.responseTruncation(); }
}
