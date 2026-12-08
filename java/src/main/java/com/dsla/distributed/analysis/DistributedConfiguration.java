package com.dsla.distributed.analysis;

import com.dsla.distributed.model.ProcessingMode;
import com.dsla.distributed.protocol.ProtocolConstants;
import com.dsla.distributed.scheduler.RetryPolicy;
import java.util.Objects;

/** Immutable coordinator and worker settings. All timeout values are milliseconds. */
public record DistributedConfiguration(int partitionSize, ProcessingMode mode, int workerParallelism,
                                       int taskThreshold, int failureThreshold, int maxConcurrentTasks,
                                       RetryPolicy retryPolicy, int connectTimeoutMs, int readTimeoutMs,
                                       int operationTimeoutMs) {
    public DistributedConfiguration {
        Objects.requireNonNull(mode);
        Objects.requireNonNull(retryPolicy);
        if (partitionSize < 1 || partitionSize > ProtocolConstants.MAX_RECORDS_PER_TASK
                || workerParallelism < 1 || workerParallelism > ProtocolConstants.MAX_PARALLELISM
                || taskThreshold < 1 || failureThreshold < 1
                || maxConcurrentTasks < 1 || maxConcurrentTasks > 64) {
            throw new IllegalArgumentException("Invalid distributed analysis configuration");
        }
        if (connectTimeoutMs < 1 || readTimeoutMs < 1 || operationTimeoutMs < connectTimeoutMs
                || operationTimeoutMs < readTimeoutMs || operationTimeoutMs > 300000) {
            throw new IllegalArgumentException("Invalid distributed communication timeouts");
        }
    }
    public static DistributedConfiguration defaults() {
        return new DistributedConfiguration(1024, ProcessingMode.FORK_JOIN, 4, 128, 5, 3,
                RetryPolicy.defaults(), ProtocolConstants.DEFAULT_CONNECT_TIMEOUT_MS,
                ProtocolConstants.DEFAULT_READ_TIMEOUT_MS, 30000);
    }
}
