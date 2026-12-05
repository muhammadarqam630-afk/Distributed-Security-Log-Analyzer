
package com.dsla.producerconsumer;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

public final class WorkerCoordinator {

    private WorkerCoordinator() {
    }

    @FunctionalInterface
    public interface InterruptibleTask {

        void run() throws InterruptedException;
    }

    public record NamedTask(
            String name,
            InterruptibleTask task) {

        public NamedTask {

            Objects.requireNonNull(name);
            Objects.requireNonNull(task);
        }
    }

    public static void execute(
            List<NamedTask> tasks)
            throws InterruptedException {

        List<NamedTask> snapshot =
                List.copyOf(tasks);

        if (Thread.currentThread().isInterrupted()) {

            throw new InterruptedException(
                    "Coordinator already interrupted"
            );
        }

        AtomicReference<Throwable> failure =
                new AtomicReference<>();

        List<Thread> workers =
                new ArrayList<>();

        List<Thread> started =
                new ArrayList<>();

        for (NamedTask namedTask : snapshot) {

            Thread worker = new Thread(() -> {

                if (failure.get() != null) {
                    return;
                }

                try {

                    namedTask.task().run();

                } catch (Throwable error) {

                    if (error instanceof InterruptedException) {

                        Thread.currentThread().interrupt();
                    }

                    if (failure.compareAndSet(null, error)) {

                        interruptWorkers(workers);
                    }

                    if (error instanceof Error fatalError) {

                        throw fatalError;
                    }
                }

            }, namedTask.name());

            workers.add(worker);
        }

        try {

            for (Thread worker : workers) {

                worker.start();

                started.add(worker);

                if (failure.get() != null) {

                    interruptWorkers(workers);
                }
            }

            for (Thread worker : started) {

                worker.join();
            }

        } catch (InterruptedException error) {

            cancelAndJoin(started);

            Thread.currentThread().interrupt();

            throw error;

        } catch (RuntimeException | Error error) {

            cancelAndJoin(started);

            throw error;
        }

        if (failure.get() != null) {

            throw new IllegalStateException(
                    "Producer-consumer worker failed",
                    failure.get()
            );
        }

        if (Thread.currentThread().isInterrupted()) {

            throw new InterruptedException(
                    "Coordinator interrupted"
            );
        }
    }

    private static void interruptWorkers(
            List<Thread> workers) {

        Thread current = Thread.currentThread();

        for (Thread worker : workers) {

            if (worker != current && worker.isAlive()) {

                worker.interrupt();
            }
        }
    }

    private static void cancelAndJoin(
            List<Thread> workers) {

        interruptWorkers(workers);

        boolean interruptedAgain = false;

        for (Thread worker : workers) {

            while (worker.isAlive()) {

                try {

                    worker.join();

                } catch (InterruptedException error) {

                    interruptedAgain = true;
                }
            }
        }

        if (interruptedAgain) {

            Thread.currentThread().interrupt();
        }
    }
}
