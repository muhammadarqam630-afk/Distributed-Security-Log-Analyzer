package com.dsla.distributed.scheduler;

/** maxAttempts includes the first attempt. Delay is applied only before retries. */
public record RetryPolicy(int maxAttempts, int retryDelayMs) {
    public RetryPolicy {
        if (maxAttempts < 1 || maxAttempts > 64) {
            throw new IllegalArgumentException("maxAttempts must be 1..64");
        }
        if (retryDelayMs < 0 || retryDelayMs > 5000) {
            throw new IllegalArgumentException("retryDelayMs must be 0..5000");
        }
    }

    public static RetryPolicy defaults() {
        return new RetryPolicy(3, 50);
    }
}
