package com.dsla.benchmark.phase5;

import com.dsla.model.LogEntry;
import com.dsla.forkjoin.ForkJoinAnalyzer;
import com.dsla.forkjoin.ForkJoinExecutionResult;

import java.util.List;

public final class ForkJoinAdapter
        implements ForkJoinEngine {

    @Override
    public Execution analyze(
            List<LogEntry> logs,
            int parallelism,
            int taskThreshold,
            int failureThreshold)
            throws InterruptedException {

        ForkJoinAnalyzer analyzer =
                new ForkJoinAnalyzer(
                    parallelism,
                    taskThreshold
                );

        ForkJoinExecutionResult execution =
                analyzer.execute(
                    logs,
                    failureThreshold
                );

        return new Execution(
            execution.securityResult(),
            execution.estimatedStealCount(),
            execution.taskStatistics().leafTasks()
        );
    }
}