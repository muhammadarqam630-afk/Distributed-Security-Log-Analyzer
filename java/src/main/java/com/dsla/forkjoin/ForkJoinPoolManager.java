
package com.dsla.forkjoin;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinTask;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ForkJoinPoolManager {

    private final int parallelism;

    public ForkJoinPoolManager(int parallelism) {

        if (parallelism < 1 || parallelism > 32767) {

            throw new IllegalArgumentException(
                    "Invalid pool parallelism"
            );
        }

        this.parallelism = parallelism;
    }

    public record PoolSnapshot(
            int parallelism,
            int poolSize,
            int activeThreads,
            int runningThreads,
            long queuedTasks,
            int queuedSubmissions,
            long estimatedSteals,
            boolean quiescent) {

        public static PoolSnapshot capture(
                ForkJoinPool pool) {

            return new PoolSnapshot(
                    pool.getParallelism(),
                    pool.getPoolSize(),
                    pool.getActiveThreadCount(),
                    pool.getRunningThreadCount(),
                    pool.getQueuedTaskCount(),
                    pool.getQueuedSubmissionCount(),
                    pool.getStealCount(),
                    pool.isQuiescent()
            );
        }
    }

    public record Execution<T>(
            T result,
            long elapsedNanos,
            PoolSnapshot finalSnapshot,
            List<PoolSnapshot> monitoringSamples,
            boolean poolTerminated) {

        public Execution {

            monitoringSamples =
                    List.copyOf(monitoringSamples);

            Objects.requireNonNull(finalSnapshot);
        }

        public double elapsedMilliseconds() {

            return elapsedNanos / 1_000_000.0;
        }
    }

    public <T> Execution<T> execute(
            ForkJoinTask<T> task,
            AtomicBoolean cancelled)
            throws InterruptedException {

        Objects.requireNonNull(task);
        Objects.requireNonNull(cancelled);

        if (Thread.currentThread().isInterrupted()) {

            cancelled.set(true);

            throw new InterruptedException(
                    "Calling thread already interrupted"
            );
        }

        long start = System.nanoTime();

        ForkJoinPool pool =
                new ForkJoinPool(parallelism);

        List<PoolSnapshot> samples =
                new ArrayList<>();

        T result;

        PoolSnapshot finalSnapshot;

        try {

            pool.submit(task);

            samples.add(
                    PoolSnapshot.capture(pool)
            );

            while (true) {

                try {

                    result = task.get(
                            10,
                            TimeUnit.MILLISECONDS
                    );

                    break;

                } catch (TimeoutException timeout) {

                    if (samples.size() < 10000) {

                        samples.add(
                                PoolSnapshot.capture(pool)
                        );
                    }

                    if (cancelled.get()) {

                        task.cancel(false);

                        throw new IllegalStateException(
                                "ForkJoin execution cancelled"
                        );
                    }
                }
            }

            finalSnapshot =
                    PoolSnapshot.capture(pool);

            samples.add(finalSnapshot);

            closePool(pool, false);

        } catch (ExecutionException error) {

            cancelled.set(true);

            task.cancel(false);

            IllegalStateException failure =
                    new IllegalStateException(
                            "ForkJoin worker failed",
                            error.getCause()
                    );

            cleanupAfterFailure(pool, failure);

            throw failure;

        } catch (InterruptedException error) {

            cancelled.set(true);

            task.cancel(false);

            cleanupAfterFailure(pool, error);

            Thread.currentThread().interrupt();

            throw error;

        } catch (RuntimeException | Error error) {

            cancelled.set(true);

            task.cancel(false);

            cleanupAfterFailure(pool, error);

            throw error;
        }

        return new Execution<>(
                result,
                System.nanoTime() - start,
                finalSnapshot,
                samples,
                pool.isTerminated()
        );
    }

    private static void cleanupAfterFailure(
            ForkJoinPool pool,
            Throwable originalFailure) {

        try {

            closePool(pool, true);

        } catch (InterruptedException error) {

            originalFailure.addSuppressed(error);

            Thread.currentThread().interrupt();

        } catch (RuntimeException error) {

            originalFailure.addSuppressed(error);
        }
    }

    static void closePool(
            ForkJoinPool pool,
            boolean immediate)
            throws InterruptedException {

        if (immediate) {

            pool.shutdownNow();

        } else {

            pool.shutdown();
        }

        boolean interrupted =
                Thread.interrupted();

        if (interrupted) {

            pool.shutdownNow();
        }

        long deadline = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(10);

        try {

            while (!pool.isTerminated()) {

                long remaining =
                        deadline - System.nanoTime();

                if (remaining <= 0) {

                    pool.shutdownNow();

                    throw new IllegalStateException(
                            "ForkJoinPool termination timed out"
                    );
                }

                try {

                    pool.awaitTermination(
                            remaining,
                            TimeUnit.NANOSECONDS
                    );

                } catch (InterruptedException error) {

                    interrupted = true;

                    pool.shutdownNow();
                }
            }

        } finally {

            if (interrupted) {

                Thread.currentThread().interrupt();
            }
        }

        if (interrupted) {

            throw new InterruptedException(
                    "Interrupted during pool shutdown"
            );
        }
    }
}
