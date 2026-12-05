package com.dsla.synchronization;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(15)
class CounterTest {

    private final RaceConditionDemo demo =
            new RaceConditionDemo();

    private void verifyCorrect(CounterMode mode)
            throws InterruptedException {

        RaceConditionDemo.CounterResult result =
                demo.run(mode, 8, 10000);

        assertEquals(80000, result.expected());

        assertEquals(80000, result.actual());

        assertEquals(0, result.lostUpdates());

        assertTrue(result.correct());
    }

    @Test
    void synchronizedMethodPreventsLostUpdates()
            throws InterruptedException {

        verifyCorrect(
            CounterMode.SYNCHRONIZED_METHOD
        );
    }

    @Test
    void synchronizedBlockPreventsLostUpdates()
            throws InterruptedException {

        verifyCorrect(
            CounterMode.SYNCHRONIZED_BLOCK
        );
    }

    @Test
    void reentrantLockPreventsLostUpdates()
            throws InterruptedException {

        verifyCorrect(
            CounterMode.REENTRANT_LOCK
        );
    }

    @Test
    void atomicCounterPreventsLostUpdates()
            throws InterruptedException {

        verifyCorrect(CounterMode.ATOMIC);
    }

    @Test
    void forcedRaceDemonstratesLostUpdate()
            throws InterruptedException {

        assertEquals(
            1,
            demo.forcedLostUpdate()
        );
    }

    @Test
    void unsafeCounterWorksWithOneWorker()
            throws InterruptedException {

        RaceConditionDemo.CounterResult result =
                demo.run(
                    CounterMode.UNSAFE,
                    1,
                    10000
                );

        assertEquals(10000, result.actual());
    }

    @Test
    void unsafeMultithreadedExperimentReturnsMeasurement()
            throws InterruptedException {

        RaceConditionDemo.CounterResult result =
                demo.run(
                    CounterMode.UNSAFE,
                    4,
                    10000
                );

        assertEquals(40000, result.expected());

        assertTrue(result.actual() > 0);

        assertTrue(result.milliseconds() > 0);
    }

    @Test
    void rejectsInvalidExperimentSettings() {

        assertThrows(
            IllegalArgumentException.class,

            () -> demo.run(
                CounterMode.ATOMIC,
                0,
                100
            )
        );

        assertThrows(
            IllegalArgumentException.class,

            () -> demo.run(
                CounterMode.ATOMIC,
                4,
                0
            )
        );
    }
}