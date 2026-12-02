
package com.dsla.parallel;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ThreadLifecycleManagerTest {

    @Test
    void shouldStartAndJoinAllWorkers()
            throws InterruptedException {

        AtomicInteger completed = new AtomicInteger();

        Thread first =
                new Thread(completed::incrementAndGet);

        Thread second =
                new Thread(completed::incrementAndGet);

        ThreadLifecycleManager.executeAndWait(
                List.of(first, second)
        );

        assertEquals(2, completed.get());

        assertFalse(first.isAlive());

        assertFalse(second.isAlive());
    }

    @Test
    void shouldStartWorkersBeforeWaiting()
            throws InterruptedException {

        CountDownLatch ready = new CountDownLatch(2);

        AtomicInteger overlapping =
                new AtomicInteger();

        Runnable work = () -> {

            ready.countDown();

            try {

                if (ready.await(3, TimeUnit.SECONDS)) {

                    overlapping.incrementAndGet();
                }

            } catch (InterruptedException error) {

                Thread.currentThread().interrupt();
            }
        };

        ThreadLifecycleManager.executeAndWait(
                List.of(
                        new Thread(work),
                        new Thread(work)
                )
        );

        assertEquals(2, overlapping.get());
    }

    @Test
    void shouldHandleEmptyWorkerList()
            throws InterruptedException {

        ThreadLifecycleManager.executeAndWait(
                List.of()
        );
    }

    @Test
    void shouldRejectPreviouslyStartedThread()
            throws InterruptedException {

        Thread worker = new Thread(() -> {});

        worker.start();
        worker.join();

        assertThrows(
                IllegalArgumentException.class,
                () -> ThreadLifecycleManager
                        .executeAndWait(List.of(worker))
        );
    }

    @Test
    void shouldRejectDuplicateThread() {

        Thread worker = new Thread(() -> {});

        assertThrows(
                IllegalArgumentException.class,
                () -> ThreadLifecycleManager
                        .executeAndWait(
                                List.of(worker, worker)
                        )
        );

        assertEquals(
                Thread.State.NEW,
                worker.getState()
        );
    }

    @Test
    void shouldCleanUpOnCoordinatorInterruption()
            throws InterruptedException {

        CountDownLatch started = new CountDownLatch(1);

        CountDownLatch blocker = new CountDownLatch(1);

        AtomicBoolean interruptionHandled =
                new AtomicBoolean();

        Thread worker = new Thread(() -> {

            started.countDown();

            try {

                blocker.await();

            } catch (InterruptedException error) {

                Thread.currentThread().interrupt();
            }
        });

        Thread coordinator = new Thread(() -> {

            try {

                ThreadLifecycleManager.executeAndWait(
                        List.of(worker)
                );

            } catch (InterruptedException error) {

                interruptionHandled.set(
                        Thread.currentThread().isInterrupted()
                );
            }
        });

        coordinator.setDaemon(true);

        worker.setDaemon(true);

        coordinator.start();

        try {

            assertTrue(
                    started.await(3, TimeUnit.SECONDS)
            );

            coordinator.interrupt();

            coordinator.join(3000);

            assertFalse(coordinator.isAlive());

            assertFalse(worker.isAlive());

            assertTrue(interruptionHandled.get());

        } finally {

            blocker.countDown();

            coordinator.interrupt();

            worker.interrupt();

            coordinator.join(3000);

            worker.join(3000);
        }
    }
}
