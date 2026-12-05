
package com.dsla.producerconsumer;

public interface LogBuffer {

    void put(QueueMessage message)
            throws InterruptedException;

    QueueMessage take()
            throws InterruptedException;

    int size();

    int capacity();
}
