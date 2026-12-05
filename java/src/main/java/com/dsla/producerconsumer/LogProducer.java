
package com.dsla.producerconsumer;

import com.dsla.model.LogEntry;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

public final class LogProducer {

    private final List<LogEntry> logs;

    private final LogBuffer buffer;

    private final int consumerCount;

    private final AtomicBoolean started =
            new AtomicBoolean(false);

    private volatile int producedCount;

    public LogProducer(
            List<LogEntry> logs,
            LogBuffer buffer,
            int consumerCount) {

        if (consumerCount < 1) {
            throw new IllegalArgumentException(
                    "Consumer count must be positive"
            );
        }

        this.logs = List.copyOf(logs);

        this.buffer = Objects.requireNonNull(buffer);

        this.consumerCount = consumerCount;
    }

    public void produce()
            throws InterruptedException {

        if (!started.compareAndSet(false, true)) {
            throw new IllegalStateException(
                    "Producer cannot run twice"
            );
        }

        for (int i = 0; i < logs.size(); i++) {

            buffer.put(
                    QueueMessage.data(i, logs.get(i))
            );

            producedCount++;
        }

        for (int i = 0; i < consumerCount; i++) {

            buffer.put(
                    QueueMessage.poisonPill()
            );
        }
    }

    public int getProducedCount() {

        return producedCount;
    }
}
