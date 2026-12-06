
package com.dsla.forkjoin;

public record ForkJoinConfiguration(
        int parallelism,
        int taskThreshold,
        int failureThreshold) {

    public static final int DEFAULT_TASK_THRESHOLD = 1024;

    public static final int DEFAULT_FAILURE_THRESHOLD = 5;

    public static final int MAX_PARALLELISM = 32767;

    public ForkJoinConfiguration {

        if (parallelism < 1
                || parallelism > MAX_PARALLELISM) {

            throw new IllegalArgumentException(
                    "Parallelism must be between 1 and 32767"
            );
        }

        if (taskThreshold < 1) {

            throw new IllegalArgumentException(
                    "Task threshold must be positive"
            );
        }

        if (failureThreshold < 1) {

            throw new IllegalArgumentException(
                    "Failure threshold must be positive"
            );
        }
    }

    public ForkJoinConfiguration(
            int parallelism,
            int taskThreshold) {

        this(
                parallelism,
                taskThreshold,
                DEFAULT_FAILURE_THRESHOLD
        );
    }

    public static ForkJoinConfiguration defaults() {

        return new ForkJoinConfiguration(
                Runtime.getRuntime().availableProcessors(),
                DEFAULT_TASK_THRESHOLD,
                DEFAULT_FAILURE_THRESHOLD
        );
    }
}
