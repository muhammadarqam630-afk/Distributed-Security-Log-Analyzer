
package com.dsla.forkjoin;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ForkJoinConfigurationTest {

    @Test
    void shouldStoreConfiguration() {

        var config =
                new ForkJoinConfiguration(4, 100, 5);

        assertEquals(4, config.parallelism());
        assertEquals(100, config.taskThreshold());
        assertEquals(5, config.failureThreshold());
    }

    @Test
    void shouldUseDefaultFailureThreshold() {

        var config =
                new ForkJoinConfiguration(4, 100);

        assertEquals(5, config.failureThreshold());
    }

    @Test
    void shouldRejectZeroParallelism() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ForkJoinConfiguration(0, 100)
        );
    }

    @Test
    void shouldRejectNegativeParallelism() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ForkJoinConfiguration(-1, 100)
        );
    }

    @Test
    void shouldRejectExcessiveParallelism() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ForkJoinConfiguration(32768, 100)
        );
    }

    @Test
    void shouldRejectZeroTaskThreshold() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ForkJoinConfiguration(4, 0)
        );
    }

    @Test
    void shouldRejectNegativeTaskThreshold() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ForkJoinConfiguration(4, -10)
        );
    }

    @Test
    void shouldRejectInvalidFailureThreshold() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ForkJoinConfiguration(4, 100, 0)
        );
    }

    @Test
    void shouldAcceptMinimumConfiguration() {

        var config =
                new ForkJoinConfiguration(1, 1, 1);

        assertEquals(1, config.parallelism());
        assertEquals(1, config.taskThreshold());
        assertEquals(1, config.failureThreshold());
    }

    @Test
    void shouldProvideValidDefaults() {

        var config = ForkJoinConfiguration.defaults();

        assertEquals(
                Runtime.getRuntime().availableProcessors(),
                config.parallelism()
        );

        assertEquals(1024, config.taskThreshold());
        assertEquals(5, config.failureThreshold());
    }
}
