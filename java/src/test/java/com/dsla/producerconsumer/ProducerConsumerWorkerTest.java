
package com.dsla.producerconsumer;

import com.dsla.model.LogEntry;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(10)
class ProducerConsumerWorkerTest {

    private LogEntry log(String status) {

        return new LogEntry(
                "2026-11-25 10:00:01",
                "192.168.1.10",
                "admin",
                status
        );
    }

    private LogBuffer buffer(
            ProducerConsumerAnalyzer.BufferMode mode,
            int capacity) {

        return mode ==
                ProducerConsumerAnalyzer.BufferMode.MANUAL

                ? new ManualBoundedBuffer(capacity)

                : new BlockingQueueBuffer(capacity);
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldProduceIndexedMessagesAndSignals(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        LogBuffer queue = buffer(mode, 4);

        LogProducer producer = new LogProducer(
                List.of(log("FAILED"), log("SUCCESS")),
                queue,
                2
        );

        producer.produce();

        assertEquals(2, producer.getProducedCount());

        assertEquals(0, queue.take().index());

        assertEquals(1, queue.take().index());

        assertTrue(queue.take().termination());

        assertTrue(queue.take().termination());

        assertEquals(0, queue.size());
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldTerminateConsumerAndReturnStatistics(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        LogBuffer queue = buffer(mode, 4);

        queue.put(QueueMessage.data(0, log("FAILED")));

        queue.put(QueueMessage.data(1, log("SUCCESS")));

        queue.put(QueueMessage.poisonPill());

        LogConsumer consumer =
                new LogConsumer(0, queue);

        consumer.consume();

        ConsumerResult result = consumer.getResult();

        assertEquals(2, result.totalLogs());

        assertEquals(1, result.successfulLogins());

        assertEquals(1, result.failedLogins());

        assertEquals(
                Map.of("192.168.1.10", 1),
                result.failuresByIp()
        );

        assertEquals(0, queue.size());
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldStopOnEmptyInput(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        LogBuffer queue = buffer(mode, 1);

        LogProducer producer =
                new LogProducer(List.of(), queue, 1);

        producer.produce();

        LogConsumer consumer =
                new LogConsumer(0, queue);

        consumer.consume();

        assertEquals(0, producer.getProducedCount());

        assertEquals(
                0,
                consumer.getResult().totalLogs()
        );
    }

    @Test
    void shouldRejectResultBeforeCompletion() {

        LogConsumer consumer =
                new LogConsumer(
                        0, new ManualBoundedBuffer(1)
                );

        assertThrows(
                IllegalStateException.class,
                consumer::getResult
        );
    }

    @Test
    void shouldProtectCompletedResult()
            throws InterruptedException {

        LogBuffer queue =
                new ManualBoundedBuffer(2);

        queue.put(QueueMessage.data(0, log("FAILED")));

        queue.put(QueueMessage.poisonPill());

        LogConsumer consumer =
                new LogConsumer(0, queue);

        consumer.consume();

        assertThrows(
                UnsupportedOperationException.class,
                () -> consumer.getResult()
                        .failuresByIp().clear()
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> consumer.getResult()
                        .messages().clear()
        );
    }

    @Test
    void shouldRejectRepeatedProducerExecution()
            throws InterruptedException {

        LogProducer producer =
                new LogProducer(
                        List.of(),
                        new ManualBoundedBuffer(1),
                        1
                );

        producer.produce();

        assertThrows(
                IllegalStateException.class,
                producer::produce
        );
    }

    @Test
    void shouldRejectRepeatedConsumerExecution()
            throws InterruptedException {

        LogBuffer queue =
                new ManualBoundedBuffer(1);

        queue.put(QueueMessage.poisonPill());

        LogConsumer consumer =
                new LogConsumer(0, queue);

        consumer.consume();

        assertThrows(
                IllegalStateException.class,
                consumer::consume
        );
    }
}
