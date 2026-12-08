
package com.dsla.distributed.worker;

import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.NetworkLogRecord;
import com.dsla.distributed.model.PartialStatistics;
import com.dsla.distributed.protocol.ProtocolConstants;

import com.dsla.forkjoin.ForkJoinAnalyzer;
import com.dsla.forkjoin.ForkJoinPartialResult;

import com.dsla.model.LogEntry;

import com.dsla.parallel.MultithreadedAnalyzer;
import com.dsla.sequential.SequentialAnalyzer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class WorkerAnalyzer {

    private final int maxParallelism;

    public WorkerAnalyzer() {

        this(
                ProtocolConstants.MAX_PARALLELISM
        );
    }

    public WorkerAnalyzer(int maxParallelism) {

        if (maxParallelism < 1
                || maxParallelism
                   > ProtocolConstants.MAX_PARALLELISM) {

            throw new IllegalArgumentException(
                    "Invalid worker parallelism limit"
            );
        }

        this.maxParallelism = maxParallelism;
    }

    public int getMaxParallelism() {

        return maxParallelism;
    }

    public PartialStatistics analyze(
            DistributedTask task)
            throws InterruptedException {

        Objects.requireNonNull(task);

        checkInterrupted();

        if (task.parallelism() > maxParallelism) {

            throw new IllegalArgumentException(
                    "Requested parallelism exceeds worker limit"
            );
        }

        List<LogEntry> logs =
                new ArrayList<>(
                        task.recordCount()
                );

        for (NetworkLogRecord record
                : task.records()) {

            checkInterrupted();

            logs.add(record.toLogEntry());
        }

        PartialStatistics statistics =
                switch (task.mode()) {

                    case SEQUENTIAL ->
                            analyzeSequential(
                                    logs,
                                    task.failureThreshold()
                            );

                    case MULTITHREADED ->
                            analyzeMultithreaded(
                                    logs,
                                    task.parallelism(),
                                    task.failureThreshold()
                            );

                    case FORK_JOIN ->
                            analyzeForkJoin(
                                    logs,
                                    task.parallelism(),
                                    task.taskThreshold(),
                                    task.failureThreshold()
                            );
                };

        checkInterrupted();

        if (statistics.totalLogs()
                != task.recordCount()) {

            throw new IllegalStateException(
                    "Worker result does not cover assigned records"
            );
        }

        return statistics;
    }

    private PartialStatistics analyzeSequential(
            List<LogEntry> logs,
            int failureThreshold) {

        var result =
                new SequentialAnalyzer(
                        failureThreshold
                ).analyze(logs, 0);

        return PartialStatistics
                .fromAnalysisResult(result);
    }

    private PartialStatistics analyzeMultithreaded(
            List<LogEntry> logs,
            int parallelism,
            int failureThreshold)
            throws InterruptedException {

        List<LogEntry> validLogs =
                new ArrayList<>();

        int invalid = 0;

        for (LogEntry log : logs) {

            checkInterrupted();

            if (ForkJoinPartialResult.classify(log)
                    == ForkJoinPartialResult
                            .Classification.INVALID) {

                invalid++;

            } else {

                validLogs.add(log);
            }
        }

        PartialStatistics validStatistics;

        if (validLogs.isEmpty()) {

            validStatistics =
                    PartialStatistics.empty();

        } else {

            var result =
                    new MultithreadedAnalyzer(
                            parallelism
                    ).analyze(
                            validLogs,
                            failureThreshold
                    );

            validStatistics =
                    PartialStatistics
                        .fromAnalysisResult(result);
        }

        PartialStatistics invalidStatistics =
                new PartialStatistics(
                        invalid,
                        0,
                        0,
                        invalid,
                        Map.of(),
                        Map.of()
                );

        return validStatistics.merge(
                invalidStatistics
        );
    }

    private PartialStatistics analyzeForkJoin(
            List<LogEntry> logs,
            int parallelism,
            int taskThreshold,
            int failureThreshold)
            throws InterruptedException {

        var execution =
                new ForkJoinAnalyzer(
                        parallelism,
                        taskThreshold,
                        failureThreshold
                ).execute(logs, 0);

        return PartialStatistics
                .fromForkJoinResult(
                        execution.partialResult()
                );
    }

    private static void checkInterrupted()
            throws InterruptedException {

        if (Thread.currentThread()
                  .isInterrupted()) {

            throw new InterruptedException(
                    "Worker analysis interrupted"
            );
        }
    }
}
