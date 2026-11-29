
package com.dsla.metrics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ExecutionTimerTest {

    @Test
    void shouldMeasureElapsedTime() {

        ExecutionTimer timer = new ExecutionTimer();

        timer.start();

        timer.stop();

        assertTrue(
                timer.getElapsedNanoseconds() >= 0
        );

        assertTrue(
                timer.getElapsedMilliseconds() >= 0
        );
    }

    @Test
    void shouldConvertTimeUnitsCorrectly() {

        ExecutionTimer timer = new ExecutionTimer();

        timer.start();

        timer.stop();

        assertEquals(
                timer.getElapsedNanoseconds()
                        / 1_000_000.0,
                timer.getElapsedMilliseconds(),
                0.000001
        );

        assertEquals(
                timer.getElapsedNanoseconds()
                        / 1_000_000_000.0,
                timer.getElapsedSeconds(),
                0.000001
        );
    }

    @Test
    void shouldRejectReadingBeforeCompletion() {

        ExecutionTimer timer = new ExecutionTimer();

        assertThrows(
                IllegalStateException.class,
                timer::getElapsedNanoseconds
        );
    }

    @Test
    void shouldRejectStoppingBeforeStarting() {

        ExecutionTimer timer = new ExecutionTimer();

        assertThrows(
                IllegalStateException.class,
                timer::stop
        );
    }
}
