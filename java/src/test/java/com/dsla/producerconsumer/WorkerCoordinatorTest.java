
package com.dsla.producerconsumer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(10)
class WorkerCoordinatorTest {

    @Test
    void shouldCompleteAllTasks()
            throws InterruptedException {

        AtomicInteger count =
                new AtomicInteger();

        WorkerCoordinator.execute(
                List.of(
                        new WorkerCoordinator.NamedTask(
                                "first",
                                count::incrementAndGet
                        ),
                        new WorkerCoordinator.NamedTask(
                                "second",
                                count::incrementAndGet
                        )
                )
        );

        assertEquals(2, count.get());
    }

    @Test
    void shouldHandleEmptyTaskList()
            throws InterruptedException {

        WorkerCoordinator.execute(List.of());
    }

    @Test
    void shouldReportWorkerFailure() {

        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> WorkerCoordinator.execute(
                        List.of(
                                new WorkerCoordinator.NamedTask(
                                        "failing-worker",
                                        () -> {
                                            throw new IllegalArgumentException(
                                                    "Test failure"
                                            );
                                        }
                                )
                        )
                )
        );

        assertInstanceOf(
                IllegalArgumentException.class,
                error.getCause()
        );
    }

    @Test
    void shouldCancelBlockedPeerAfterFailure() {

        CountDownLatch ready =
                new CountDownLatch(1);

        CountDownLatch blocker =
                new CountDownLatch(1);

        AtomicBoolean cancelled =
                new AtomicBoolean();

        try {

            assertThrows(
                    IllegalStateException.class,
                    () -> WorkerCoordinator.execute(
                            List.of(
                                    new WorkerCoordinator.NamedTask(
                                            "blocked-worker",
                                            () -> {

                                                ready.countDown();

                                                try {

                                                    blocker.await();

                                                } catch (InterruptedException e) {

                                                    cancelled.set(true);

                                                    throw e;
                                                }
                                            }
                                    ),
                                    new WorkerCoordinator.NamedTask(
                                            "failing-worker",
                                            () -> {

                                                if (!ready.await(
                                                        3, TimeUnit.SECONDS)) {

                                                    throw new IllegalStateException(
                                                            "Peer did not start"
                                                    );
                                                }

                                                throw new IllegalArgumentException(
                                                        "Injected failure"
                                                );
                                            }
                                    )
                            )
                    )
            );

            assertTrue(cancelled.get());

        } finally {

            blocker.countDown();
        }
    }

    @Test
    void shouldCancelWorkersWhenCoordinatorInterrupted()
            throws InterruptedException {

        CountDownLatch ready =
                new CountDownLatch(1);

        CountDownLatch blocker =
                new CountDownLatch(1);

        AtomicBoolean cancelled =
                new AtomicBoolean();

        AtomicBoolean preserved =
                new AtomicBoolean();

        AtomicReference<Throwable> unexpected =
                new AtomicReference<>();

        Thread coordinator = new Thread(() -> {

            try {

                WorkerCoordinator.execute(
                        List.of(
                                new WorkerCoordinator.NamedTask(
                                        "interruptible-worker",
                                        () -> {

                                            ready.countDown();

                                            try {

                                                blocker.await();

                                            } catch (InterruptedException e) {

                                                cancelled.set(true);

                                                throw e;
                                            }
                                        }
                                )
                        )
                );

            } catch (InterruptedException error) {

                preserved.set(
                        Thread.currentThread().isInterrupted()
                );

            } catch (Throwable error) {

                unexpected.set(error);
            }
        });

        coordinator.setDaemon(true);

        coordinator.start();

        try {

            assertTrue(
                    ready.await(3, TimeUnit.SECONDS)
            );

            coordinator.interrupt();

            coordinator.join(3000);

            assertFalse(coordinator.isAlive());

            assertNull(unexpected.get());

            assertTrue(cancelled.get());

            assertTrue(preserved.get());

        } finally {

            blocker.countDown();

            coordinator.interrupt();

            coordinator.join(3000);
        }
    }

    @Test
    void shouldRejectAlreadyInterruptedCoordinator()
            throws InterruptedException {

        Thread.currentThread().interrupt();

        try {

            assertThrows(
                    InterruptedException.class,
                    () -> WorkerCoordinator.execute(
                            List.of()
                    )
            );

            assertTrue(
                    Thread.currentThread().isInterrupted()
            );

        } finally {

            Thread.interrupted();
        }
    }
}
