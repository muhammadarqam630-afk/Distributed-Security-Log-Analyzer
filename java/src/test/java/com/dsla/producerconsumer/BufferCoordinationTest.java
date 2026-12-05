
package com.dsla.producerconsumer;

import com.dsla.model.LogEntry;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.Timeout;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(value = 10, unit = TimeUnit.SECONDS)
class BufferCoordinationTest {

    private LogBuffer buffer(
            ProducerConsumerAnalyzer.BufferMode mode) {

        return mode ==
                ProducerConsumerAnalyzer.BufferMode.MANUAL

                ? new ManualBoundedBuffer(1)

                : new BlockingQueueBuffer(1);
    }

    private QueueMessage message(int index) {

        return QueueMessage.data(
                index,
                new LogEntry(
                        "2026-11-25 10:00:01",
                        "192.168.1.10",
                        "admin",
                        "FAILED"
                )
        );
    }

    private void awaitWaiting(Thread worker)
            throws InterruptedException {

        long deadline = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(3);

        while (worker.getState() != Thread.State.WAITING
                && System.nanoTime() < deadline) {

            Thread.sleep(1);
        }

        assertEquals(
                Thread.State.WAITING,
                worker.getState()
        );
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldBlockProducerWhenFull(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        LogBuffer queue = buffer(mode);

        queue.put(message(0));

        AtomicBoolean completed =
                new AtomicBoolean();

        Thread producer = new Thread(() -> {

            try {

                queue.put(message(1));

                completed.set(true);

            } catch (InterruptedException error) {

                Thread.currentThread().interrupt();
            }
        });

        producer.setDaemon(true);

        producer.start();

        try {

            awaitWaiting(producer);

            assertFalse(completed.get());

            assertEquals(1, queue.size());

            assertEquals(0, queue.take().index());

            producer.join(3000);

            assertFalse(producer.isAlive());

            assertTrue(completed.get());

            assertEquals(1, queue.take().index());

        } finally {

            producer.interrupt();

            producer.join(3000);
        }
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldBlockConsumerWhenEmpty(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        LogBuffer queue = buffer(mode);

        AtomicReference<QueueMessage> received =
                new AtomicReference<>();

        Thread consumer = new Thread(() -> {

            try {

                received.set(queue.take());

            } catch (InterruptedException error) {

                Thread.currentThread().interrupt();
            }
        });

        consumer.setDaemon(true);

        consumer.start();

        try {

            awaitWaiting(consumer);

            assertNull(received.get());

            QueueMessage input = message(0);

            queue.put(input);

            consumer.join(3000);

            assertFalse(consumer.isAlive());

            assertSame(input, received.get());

        } finally {

            consumer.interrupt();

            consumer.join(3000);
        }
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldInterruptBlockedProducer(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        LogBuffer queue = buffer(mode);

        queue.put(message(0));

        AtomicBoolean interrupted =
                new AtomicBoolean();

        Thread producer = new Thread(() -> {

            try {

                queue.put(message(1));

            } catch (InterruptedException error) {

                interrupted.set(true);

                Thread.currentThread().interrupt();
            }
        });

        producer.setDaemon(true);

        producer.start();

        try {

            awaitWaiting(producer);

            producer.interrupt();

            producer.join(3000);

            assertFalse(producer.isAlive());

            assertTrue(interrupted.get());

            assertEquals(1, queue.size());

        } finally {

            producer.interrupt();

            producer.join(3000);
        }
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldInterruptBlockedConsumer(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        LogBuffer queue = buffer(mode);

        AtomicBoolean interrupted =
                new AtomicBoolean();

        CountDownLatch entered =
                new CountDownLatch(1);

        Thread consumer = new Thread(() -> {

            entered.countDown();

            try {

                queue.take();

            } catch (InterruptedException error) {

                interrupted.set(true);

                Thread.currentThread().interrupt();
            }
        });

        consumer.setDaemon(true);

        consumer.start();

        try {

            assertTrue(
                    entered.await(3, TimeUnit.SECONDS)
            );

            awaitWaiting(consumer);

            consumer.interrupt();

            consumer.join(3000);

            assertFalse(consumer.isAlive());

            assertTrue(interrupted.get());

            assertEquals(0, queue.size());

        } finally {

            consumer.interrupt();

            consumer.join(3000);
        }
    }
}
