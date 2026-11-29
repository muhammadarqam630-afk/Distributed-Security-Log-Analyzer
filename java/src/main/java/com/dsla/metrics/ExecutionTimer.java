
package com.dsla.metrics;

public class ExecutionTimer {

    private long startTime;
    private long endTime;

    private boolean started;
    private boolean stopped;

    public void start() {

        startTime = System.nanoTime();

        started = true;
        stopped = false;
    }

    public void stop() {

        if (!started || stopped) {
            throw new IllegalStateException(
                    "Timer is not running"
            );
        }

        endTime = System.nanoTime();
        stopped = true;
    }

    public long getElapsedNanoseconds() {

        if (!started || !stopped) {
            throw new IllegalStateException(
                    "Timer has not completed"
            );
        }

        return endTime - startTime;
    }

    public double getElapsedMilliseconds() {

        return getElapsedNanoseconds()
                / 1_000_000.0;
    }

    public double getElapsedSeconds() {

        return getElapsedNanoseconds()
                / 1_000_000_000.0;
    }
}
