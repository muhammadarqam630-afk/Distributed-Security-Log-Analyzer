package com.dsla.synchronization;

import java.util.concurrent.atomic.AtomicInteger;

public final class AtomicCounter implements Counter {

    private final AtomicInteger value =
            new AtomicInteger();

    @Override
    public void increment() {

        value.incrementAndGet();
    }

    @Override
    public int getValue() {

        return value.get();
    }
}