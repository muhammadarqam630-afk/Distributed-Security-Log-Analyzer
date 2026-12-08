package com.dsla.distributed.analysis;

import com.dsla.distributed.model.ProcessingMode;
import com.dsla.distributed.protocol.ProtocolConstants;
import com.dsla.distributed.scheduler.RetryPolicy;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DistributedConfigurationTest {
    private DistributedConfiguration config(int size, int p, int leaf, int failures, int concurrency,
                                            int connect, int read, int deadline) {
        return new DistributedConfiguration(size, ProcessingMode.FORK_JOIN, p, leaf, failures, concurrency,
                RetryPolicy.defaults(), connect, read, deadline);
    }
    @Test void defaultConfiguration() {
        var c = DistributedConfiguration.defaults();
        assertEquals(1024, c.partitionSize());
        assertEquals(ProcessingMode.FORK_JOIN, c.mode());
        assertEquals(4, c.workerParallelism());
        assertEquals(128, c.taskThreshold());
        assertEquals(5, c.failureThreshold());
        assertEquals(3, c.maxConcurrentTasks());
        assertEquals(3, c.retryPolicy().maxAttempts());
        assertEquals(30000, c.operationTimeoutMs());
    }
    @Test void acceptsValidBoundaries() {
        assertDoesNotThrow(() -> config(1, 1, 1, 1, 1, 1, 1, 1));
        assertDoesNotThrow(() -> config(ProtocolConstants.MAX_RECORDS_PER_TASK, ProtocolConstants.MAX_PARALLELISM,
                128, 5, 64, 2000, 15000, 300000));
    }
    @Test void rejectsPartitionAndParallelismOutsideLimits() {
        assertThrows(IllegalArgumentException.class, () -> config(0, 1, 1, 5, 1, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> config(ProtocolConstants.MAX_RECORDS_PER_TASK + 1, 1, 1, 5, 1, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> config(1, ProtocolConstants.MAX_PARALLELISM + 1, 1, 5, 1, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> config(1, 0, 1, 5, 1, 1, 1, 1));
    }
    @Test void rejectsInvalidThresholdsAndConcurrency() {
        assertThrows(IllegalArgumentException.class, () -> config(1, 1, 0, 5, 1, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> config(1, 1, 1, 0, 1, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> config(1, 1, 1, 5, 65, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> config(1, 1, 1, 5, 0, 1, 1, 1));
    }
    @Test void rejectsInvalidTimeouts() {
        assertThrows(IllegalArgumentException.class, () -> config(1, 1, 1, 5, 1, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> config(1, 1, 1, 5, 1, 1, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> config(1, 1, 1, 5, 1, 100, 200, 99));
        assertThrows(IllegalArgumentException.class, () -> config(1, 1, 1, 5, 1, 1, 1, 300001));
    }
    @Test void rejectsNullModeAndPolicy() {
        assertThrows(NullPointerException.class, () -> new DistributedConfiguration(1, null, 1, 1, 5, 1,
                RetryPolicy.defaults(), 1, 1, 1));
        assertThrows(NullPointerException.class, () -> new DistributedConfiguration(1, ProcessingMode.SEQUENTIAL, 1, 1, 5, 1,
                null, 1, 1, 1));
    }
}
