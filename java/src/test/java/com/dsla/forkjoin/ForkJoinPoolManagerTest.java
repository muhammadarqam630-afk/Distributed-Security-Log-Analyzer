
package com.dsla.forkjoin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.RecursiveTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(30)
class ForkJoinPoolManagerTest {

    @Test
    void shouldReturnTaskResult()
            throws InterruptedException {

        var manager = new ForkJoinPoolManager(2);

        var task = new RecursiveTask<Integer>() {

            @Override
            protected Integer compute() {

                return 42;
            }
        };

        var result = manager.execute(
                task,
                new AtomicBoolean()
        );

        assertEquals(42, result.result());
        assertTrue(result.poolTerminated());
    }

    @Test
    void shouldRejectZeroParallelism() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ForkJoinPoolManager(0)
        );
    }

    @Test
    void shouldRejectExcessiveParallelism() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ForkJoinPoolManager(32768)
        );
    }

    @Test
    void shouldCapturePoolMonitoring()
            throws InterruptedException {

        var task = new RecursiveTask<Integer>() {

            @Override
            protected Integer compute() {

                return 10;
            }
        };

        var result =
                new ForkJoinPoolManager(4)
                        .execute(
                                task,
                                new AtomicBoolean()
                        );

        assertEquals(
                4,
                result.finalSnapshot().parallelism()
        );

        assertTrue(
                result.finalSnapshot()
                        .estimatedSteals() >= 0
        );

        assertFalse(
                result.monitoringSamples().isEmpty()
        );
    }

    @Test
    void shouldMeasureExecutionTime()
            throws InterruptedException {

        var task = new RecursiveTask<Integer>() {

            @Override
            protected Integer compute() {

                return 1;
            }
        };

        var result =
                new ForkJoinPoolManager(2)
                        .execute(
                                task,
                                new AtomicBoolean()
                        );

        assertTrue(result.elapsedNanos() >= 0);
        assertTrue(result.elapsedMilliseconds() >= 0);
    }

    @Test
    void shouldProtectMonitoringSamples()
            throws InterruptedException {

        var task = new RecursiveTask<Integer>() {

            @Override
            protected Integer compute() {

                return 1;
            }
        };

        var result =
                new ForkJoinPoolManager(2)
                        .execute(
                                task,
                                new AtomicBoolean()
                        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> result.monitoringSamples().clear()
        );
    }

    @Test
    void shouldPropagateWorkerFailure() {

        var cancelled =
                new AtomicBoolean(false);

        var task = new RecursiveTask<Integer>() {

            @Override
            protected Integer compute() {

                throw new IllegalArgumentException(
                        "Intentional worker failure"
                );
            }
        };

        assertThrows(
                IllegalStateException.class,
                () -> new ForkJoinPoolManager(2)
                        .execute(task, cancelled)
        );

        assertTrue(cancelled.get());
    }

    @Test
    void shouldRespectExistingInterruption() {

        var task = new RecursiveTask<Integer>() {

            @Override
            protected Integer compute() {

                return 1;
            }
        };

        var cancelled =
                new AtomicBoolean(false);

        Thread.currentThread().interrupt();

        try {

            assertThrows(
                    InterruptedException.class,
                    () -> new ForkJoinPoolManager(2)
                            .execute(task, cancelled)
            );

            assertTrue(cancelled.get());

            assertTrue(
                    Thread.currentThread().isInterrupted()
            );

        } finally {

            Thread.interrupted();
        }
    }

    @Test
    void shouldInterruptActiveExecution()
            throws InterruptedException {

        CountDownLatch started =
                new CountDownLatch(1);

        CountDownLatch stopped =
                new CountDownLatch(1);

        AtomicBoolean cancelled =
                new AtomicBoolean(false);

        AtomicBoolean interruptionPreserved =
                new AtomicBoolean(false);

        AtomicReference<Throwable> unexpected =
                new AtomicReference<>();

        var task = new RecursiveTask<Integer>() {

            @Override
            protected Integer compute() {

                started.countDown();

                try {

                    while (!cancelled.get()
                            && !Thread.currentThread()
                                      .isInterrupted()) {

                        java.util.concurrent.locks.LockSupport
                                .parkNanos(1_000_000);
                    }

                    return 0;

                } finally {

                    stopped.countDown();
                }
            }
        };

        Thread caller = new Thread(() -> {

            try {

                new ForkJoinPoolManager(2)
                        .execute(task, cancelled);

                unexpected.set(
                        new AssertionError(
                                "Execution returned normally"
                        )
                );

            } catch (InterruptedException error) {

                interruptionPreserved.set(
                        Thread.currentThread()
                                .isInterrupted()
                );

            } catch (Throwable error) {

                unexpected.set(error);
            }
        });

        caller.setDaemon(true);

        try {

            caller.start();

            assertTrue(
                    started.await(
                            5, TimeUnit.SECONDS
                    )
            );

            caller.interrupt();

            caller.join(15000);

            assertFalse(caller.isAlive());

            assertTrue(cancelled.get());

            assertTrue(
                    interruptionPreserved.get()
            );

            assertTrue(
                    stopped.await(
                            5, TimeUnit.SECONDS
                    )
            );

            assertNull(unexpected.get());

        } finally {

            cancelled.set(true);

            caller.interrupt();

            caller.join(2000);
        }
    }

    @Test
    void shouldSupportRepeatedIndependentPools()
            throws InterruptedException {

        var manager = new ForkJoinPoolManager(2);

        for (int i = 0; i < 10; i++) {

            var task = new RecursiveTask<Integer>() {

                @Override
                protected Integer compute() {

                    return 100;
                }
            };

            var result = manager.execute(
                    task,
                    new AtomicBoolean()
            );

            assertEquals(100, result.result());

            assertTrue(result.poolTerminated());
        }
    }
}
