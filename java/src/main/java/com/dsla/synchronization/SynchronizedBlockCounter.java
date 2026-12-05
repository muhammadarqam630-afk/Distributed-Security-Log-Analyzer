package com.dsla.synchronization;

public final class SynchronizedBlockCounter
        implements Counter {

    private final Object monitor = new Object();

    private int value;

    @Override
    public void increment() {

        synchronized (monitor) {

            value++;
        }
    }

    @Override
    public int getValue() {

        synchronized (monitor) {

            return value;
        }
    }
}