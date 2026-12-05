
package com.dsla.producerconsumer;

import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

public final class BlockingQueueBuffer
        implements LogBuffer {

    private final int capacity;

    private final BlockingQueue<QueueMessage> queue;

    public BlockingQueueBuffer(int capacity) {

        if (capacity < 1) {
            throw new IllegalArgumentException(
                    "Queue capacity must be positive"
            );
        }

        this.capacity = capacity;

        this.queue = new ArrayBlockingQueue<>(capacity);
    }

    @Override
    public void put(QueueMessage message)
            throws InterruptedException {

        queue.put(Objects.requireNonNull(message));
    }

    @Override
    public QueueMessage take()
            throws InterruptedException {

        return queue.take();
    }

    @Override
    public int size() {

        return queue.size();
    }

    @Override
    public int capacity() {

        return capacity;
    }
}
