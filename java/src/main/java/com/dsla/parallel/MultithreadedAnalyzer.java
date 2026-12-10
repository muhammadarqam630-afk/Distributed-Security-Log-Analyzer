
package com.dsla.parallel;

import com.dsla.model.LogEntry;
import com.dsla.detection.GlobalThreatAnalysis;
import com.dsla.model.AnalysisResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class MultithreadedAnalyzer {

    public enum WorkerMode {

        RUNNABLE,
        THREAD
    }

    private final int requestedThreads;

    private final WorkerMode mode;

    public MultithreadedAnalyzer(int requestedThreads) {

        this(requestedThreads, WorkerMode.RUNNABLE);
    }

    public MultithreadedAnalyzer(
            int requestedThreads,
            WorkerMode mode) {

        if (requestedThreads < 1) {

            throw new IllegalArgumentException(
                    "Thread count must be positive"
            );
        }

        this.requestedThreads = requestedThreads;

        this.mode = Objects.requireNonNull(mode);
    }

    public List<PartialAnalysisResult> analyzePartials(
            List<LogEntry> logs)
            throws InterruptedException {

        return analyzePartials(logs, false);
    }

    private List<PartialAnalysisResult> analyzePartials(List<LogEntry> logs, boolean validateFields)
            throws InterruptedException {

        List<List<LogEntry>> partitions =
                LogPartitioner.partition(
                        logs,
                        requestedThreads
                );

        if (partitions.isEmpty()) {

            return List.of();
        }

        List<PartialAnalysisResult> results =
                new ArrayList<>();

        if (mode == WorkerMode.RUNNABLE) {

            List<AnalysisRunnable> workers =
                    new ArrayList<>();

            List<Thread> threads =
                    new ArrayList<>();

            for (int i = 0; i < partitions.size(); i++) {

                AnalysisRunnable worker =
                        new AnalysisRunnable(
                                i,
                                partitions.get(i),
                                validateFields
                        );

                Thread thread = new Thread(
                        worker,
                        "dsla-runnable-" + i
                );

                workers.add(worker);

                threads.add(thread);
            }

            ThreadLifecycleManager.executeAndWait(
                    threads
            );

            for (AnalysisRunnable worker : workers) {

                results.add(worker.getResult());
            }

        } else {

            List<AnalysisThread> workers =
                    new ArrayList<>();

            for (int i = 0; i < partitions.size(); i++) {

                workers.add(
                        new AnalysisThread(
                                i,
                                partitions.get(i),
                                validateFields
                        )
                );
            }

            ThreadLifecycleManager.executeAndWait(
                    workers
            );

            for (AnalysisThread worker : workers) {

                results.add(worker.getResult());
            }
        }

        return List.copyOf(results);
    }

    public ResultMerger.MergedStatistics analyzeStatistics(
            List<LogEntry> logs)
            throws InterruptedException {

        return ResultMerger.mergeStatistics(
                analyzePartials(logs)
        );
    }

    public AnalysisResult analyze(
            List<LogEntry> logs)
            throws InterruptedException {

        return ResultMerger.merge(
                analyzePartials(logs)
        );
    }

    public AnalysisResult analyze(
            List<LogEntry> logs,
            int failureThreshold)
            throws InterruptedException {

        if (failureThreshold < 1) {

            throw new IllegalArgumentException(
                    "Threshold must be positive"
            );
        }

        return ResultMerger.merge(
                analyzePartials(logs),
                failureThreshold
        );
    }

    public AnalysisResult analyzeSecurity(List<LogEntry> logs, int readerInvalid, int failureThreshold)
            throws InterruptedException {
        var merged = ResultMerger.mergeStatistics(analyzePartials(logs, true));
        return GlobalThreatAnalysis.finish(merged.records(), readerInvalid, merged.successfulLogins(),
                merged.failedLogins(), merged.failuresByIp(), merged.failuresByUsername(), failureThreshold);
    }

    public int getRequestedThreads() {

        return requestedThreads;
    }

    public WorkerMode getMode() {

        return mode;
    }

    public int getActualThreadCount(int logCount) {

        if (logCount < 0) {

            throw new IllegalArgumentException(
                    "Log count cannot be negative"
            );
        }

        return Math.min(
                requestedThreads,
                logCount
        );
    }
}
