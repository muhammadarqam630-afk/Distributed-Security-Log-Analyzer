package com.dsla.distributed.scheduler;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RetryPolicyTest {
    @Test void defaultsAreBounded() {
        assertEquals(3, RetryPolicy.defaults().maxAttempts());
        assertEquals(50, RetryPolicy.defaults().retryDelayMs());
    }
    @Test void acceptsBoundaryValues() {
        assertEquals(1, new RetryPolicy(1, 0).maxAttempts());
        assertEquals(5000, new RetryPolicy(64, 5000).retryDelayMs());
    }
    @Test void rejectsInvalidAttempts() {
        for (int n : new int[]{-1, 0, 65})
            assertThrows(IllegalArgumentException.class, () -> new RetryPolicy(n, 0));
    }
    @Test void rejectsInvalidDelay() {
        for (int n : new int[]{-1, 5001})
            assertThrows(IllegalArgumentException.class, () -> new RetryPolicy(2, n));
    }
}
