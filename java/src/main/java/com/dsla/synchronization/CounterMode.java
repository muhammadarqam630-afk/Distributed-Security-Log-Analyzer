package com.dsla.synchronization;

public enum CounterMode {

    UNSAFE,

    SYNCHRONIZED_METHOD,

    SYNCHRONIZED_BLOCK,

    REENTRANT_LOCK,

    ATOMIC;

    public Counter createCounter() {

        return switch (this) {

            case UNSAFE ->
                new UnsafeCounter();

            case SYNCHRONIZED_METHOD ->
                new SynchronizedMethodCounter();

            case SYNCHRONIZED_BLOCK ->
                new SynchronizedBlockCounter();

            case REENTRANT_LOCK ->
                new LockCounter();

            case ATOMIC ->
                new AtomicCounter();
        };
    }
}