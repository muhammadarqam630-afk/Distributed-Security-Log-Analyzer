package com.dsla.benchmark.phase5;

import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;

import java.util.List;
import java.util.Objects;

@FunctionalInterface
public interface ForkJoinEngine {

    record Execution(
            AnalysisResult result,
            long stealCount,
            long leafTasks) {

        public Execution {

            Objects.requireNonNull(result);

            if (stealCount < -1 || leafTasks < -1) {

                throw new IllegalArgumentException(
                    "Invalid telemetry values"
                );
            }
        }
    }

    Execution analyze(
        List<LogEntry> logs,
        int parallelism,
        int taskThreshold,
        int failureThreshold
    ) throws InterruptedException;
}