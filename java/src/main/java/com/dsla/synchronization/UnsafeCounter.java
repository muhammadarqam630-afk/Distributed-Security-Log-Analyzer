package com.dsla.synchronization;

public final class UnsafeCounter implements Counter {

    private int value;

    @Override
    public void increment() {

        value++;
    }

    @Override
    public int getValue() {

        return value;
    }
}