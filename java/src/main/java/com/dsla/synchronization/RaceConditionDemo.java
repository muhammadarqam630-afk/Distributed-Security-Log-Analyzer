package com.dsla.synchronization;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ExecutionException;

public final class RaceConditionDemo {

    public record CounterResult(
            CounterMode mode,
            int threads,
            int incrementsPerThread,
            int expected,
            int actual,
            double milliseconds) {

        public int lostUpdates() {

            return expected - actual;
        }

        public boolean correct() {

            return expected == actual;
        }

        public double attemptedThroughput() {

            return expected * 1000.0 / milliseconds;
        }

        public double retainedThroughput() {

            return actual * 1000.0 / milliseconds;
        }
    }

    public int forcedLostUpdate()
            throws InterruptedException {

        int[] counter = {0};

        CyclicBarrier barrier =
                new CyclicBarrier(2);

        ExecutorService pool =
                Executors.newFixedThreadPool(2);

        try {

            Runnable operation = () -> {

                int local = counter[0];

                try {

                    barrier.await();

                } catch (Exception e) {

                    throw new IllegalStateException(e);
                }

                counter[0] = local + 1;
            };

            Future<?> first =
                    pool.submit(operation);

            Future<?> second =
                    pool.submit(operation);

            await(first);

            await(second);

            return counter[0];

        } finally {

            pool.shutdownNow();
        }
    }

    public CounterResult run(
            CounterMode mode,
            int threads,
            int increments)
            throws InterruptedException {

        if (threads < 1 || increments < 1) {

            throw new IllegalArgumentException(
                "Threads and increments must be positive"
            );
        }

        int expected =
                Math.multiplyExact(threads, increments);

        Counter counter = mode.createCounter();

        ExecutorService pool =
                Executors.newFixedThreadPool(threads);

        CountDownLatch ready =
                new CountDownLatch(threads);

        CountDownLatch startSignal =
                new CountDownLatch(1);

        List<Future<?>> futures =
                new ArrayList<>();

        try {

            for (int i = 0; i < threads; i++) {

                futures.add(
                    pool.submit(() -> {

                        ready.countDown();

                        startSignal.await();

                        for (int j = 0; j < increments; j++) {

                            if (Thread.currentThread()
                                      .isInterrupted()) {

                                throw new InterruptedException();
                            }

                            counter.increment();
                        }

                        return null;
                    })
                );
            }

            ready.await();

            long start = System.nanoTime();

            startSignal.countDown();

            for (Future<?> future : futures) {

                await(future);
            }

            double milliseconds = Math.max(
                1,
                System.nanoTime() - start
            ) / 1_000_000.0;

            return new CounterResult(
                mode,
                threads,
                increments,
                expected,
                counter.getValue(),
                milliseconds
            );

        } finally {

            startSignal.countDown();

            pool.shutdownNow();
        }
    }

    private static void await(Future<?> future)
            throws InterruptedException {

        try {

            future.get();

        } catch (ExecutionException e) {

            throw new IllegalStateException(
                "Worker execution failed",
                e.getCause()
            );
        }
    }

    public static void main(String[] args)
            throws InterruptedException {

        RaceConditionDemo demo =
                new RaceConditionDemo();

        System.out.println(
            "Forced race expected: 2"
        );

        System.out.println(
            "Forced race actual: "
            + demo.forcedLostUpdate()
        );

        int threads = args.length > 0
                ? Integer.parseInt(args[0])
                : 8;

        int increments = args.length > 1
                ? Integer.parseInt(args[1])
                : 100000;

        for (CounterMode mode : CounterMode.values()) {

            CounterResult result =
                    demo.run(mode, threads, increments);

            System.out.printf(
                Locale.ROOT,
                "%s | expected=%d | actual=%d "
                + "| lost=%d | time=%.4f ms "
                + "| correct=%b%n",

                result.mode(),
                result.expected(),
                result.actual(),
                result.lostUpdates(),
                result.milliseconds(),
                result.correct()
            );
        }
    }
}