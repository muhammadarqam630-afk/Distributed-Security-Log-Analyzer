
package com.dsla.parallel;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.HashSet;

public final class ThreadLifecycleManager {

    private ThreadLifecycleManager() {
    }

    public static void executeAndWait(
            List<? extends Thread> threads)
            throws InterruptedException {

        List<? extends Thread> snapshot =
                List.copyOf(threads);

        if (new HashSet<>(snapshot).size()
                != snapshot.size()) {

            throw new IllegalArgumentException(
                    "Duplicate worker threads"
            );
        }

        for (Thread thread : snapshot) {

            Objects.requireNonNull(thread);

            if (thread.getState() != Thread.State.NEW) {

                throw new IllegalArgumentException(
                        "Worker must be in NEW state: "
                                + thread.getName()
                );
            }
        }

        List<Thread> started = new ArrayList<>();

        try {

            for (Thread thread : snapshot) {

                thread.start();

                started.add(thread);
            }

            for (Thread thread : started) {

                thread.join();
            }

        } catch (InterruptedException error) {

            interruptAndJoin(started);

            Thread.currentThread().interrupt();

            throw error;

        } catch (RuntimeException | Error error) {

            interruptAndJoin(started);

            throw error;
        }
    }

    private static void interruptAndJoin(
            List<Thread> started) {

        for (Thread thread : started) {

            thread.interrupt();
        }

        boolean interruptedAgain = false;

        for (Thread thread : started) {

            while (thread.isAlive()) {

                try {

                    thread.join();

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
