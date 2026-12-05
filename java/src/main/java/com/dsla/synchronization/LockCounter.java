package com.dsla.synchronization;

import java.util.concurrent.locks.ReentrantLock;

public final class LockCounter implements Counter {

    private final ReentrantLock lock =
            new ReentrantLock();

    private int value;

    @Override
    public void increment() {

        lock.lock();

        try {

            value++;

        } finally {

            lock.unlock();
        }
    }

    @Override
    public int getValue() {

        lock.lock();

        try {

            return value;

        } finally {

            lock.unlock();
        }
    }
}