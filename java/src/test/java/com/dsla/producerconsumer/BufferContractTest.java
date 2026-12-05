
package com.dsla.producerconsumer;

import com.dsla.model.LogEntry;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Timeout;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(value = 10, unit = TimeUnit.SECONDS)
class BufferContractTest {

    private LogBuffer buffer(
            ProducerConsumerAnalyzer.BufferMode mode,
            int capacity) {

        return switch (mode) {

            case MANUAL ->
                    new ManualBoundedBuffer(capacity);

            case BLOCKING_QUEUE ->
                    new BlockingQueueBuffer(capacity);
        };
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

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldStartEmpty(
            ProducerConsumerAnalyzer.BufferMode mode) {

        LogBuffer queue = buffer(mode, 3);

        assertEquals(0, queue.size());

        assertEquals(3, queue.capacity());
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldInsertAndRemove(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        LogBuffer queue = buffer(mode, 2);

        QueueMessage input = message(0);

        queue.put(input);

        assertEquals(1, queue.size());

        assertSame(input, queue.take());

        assertEquals(0, queue.size());
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldMaintainFifoOrder(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        LogBuffer queue = buffer(mode, 3);

        queue.put(message(0));

        queue.put(message(1));

        queue.put(message(2));

        assertEquals(0, queue.take().index());

        assertEquals(1, queue.take().index());

        assertEquals(2, queue.take().index());
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldSupportCapacityOne(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        LogBuffer queue = buffer(mode, 1);

        queue.put(message(0));

        assertEquals(1, queue.size());

        queue.take();

        queue.put(message(1));

        assertEquals(1, queue.take().index());
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldRejectZeroCapacity(
            ProducerConsumerAnalyzer.BufferMode mode) {

        assertThrows(
                IllegalArgumentException.class,
                () -> buffer(mode, 0)
        );
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldRejectNegativeCapacity(
            ProducerConsumerAnalyzer.BufferMode mode) {

        assertThrows(
                IllegalArgumentException.class,
                () -> buffer(mode, -1)
        );
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldRejectNullMessage(
            ProducerConsumerAnalyzer.BufferMode mode) {

        LogBuffer queue = buffer(mode, 2);

        assertThrows(
                NullPointerException.class,
                () -> queue.put(null)
        );
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldTransferPoisonPill(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        LogBuffer queue = buffer(mode, 1);

        queue.put(QueueMessage.poisonPill());

        assertTrue(queue.take().termination());
    }
}
