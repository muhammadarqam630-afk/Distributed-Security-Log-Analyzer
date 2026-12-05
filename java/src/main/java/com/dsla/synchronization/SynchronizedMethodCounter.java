package com.dsla.synchronization;

public final class SynchronizedMethodCounter
        implements Counter {

    private int value;

    @Override
    public synchronized void increment() {

        value++;
    }

    @Override
    public synchronized int getValue() {

        return value;
    }
}