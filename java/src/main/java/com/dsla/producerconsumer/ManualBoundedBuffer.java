
package com.dsla.producerconsumer;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

public final class ManualBoundedBuffer
        implements LogBuffer {

    private final int capacity;

    private final Deque<QueueMessage> queue =
            new ArrayDeque<>();

    public ManualBoundedBuffer(int capacity) {

        if (capacity < 1) {
            throw new IllegalArgumentException(
                    "Queue capacity must be positive"
            );
        }

        this.capacity = capacity;
    }

    @Override
    public synchronized void put(
            QueueMessage message)
            throws InterruptedException {

        Objects.requireNonNull(message);

        if (Thread.interrupted()) {
            throw new InterruptedException();
        }

        while (queue.size() >= capacity) {

            wait();
        }

        queue.addLast(message);

        notifyAll();
    }

    @Override
    public synchronized QueueMessage take()
            throws InterruptedException {

        if (Thread.interrupted()) {
            throw new InterruptedException();
        }

        while (queue.isEmpty()) {

            wait();
        }

        QueueMessage message =
                queue.removeFirst();

        notifyAll();

        return message;
    }

    @Override
    public synchronized int size() {

        return queue.size();
    }

    @Override
    public int capacity() {

        return capacity;
    }
}
