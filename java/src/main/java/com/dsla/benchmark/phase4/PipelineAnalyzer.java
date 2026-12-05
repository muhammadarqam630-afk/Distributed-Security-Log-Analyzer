package com.dsla.benchmark.phase4;

import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;

import java.util.List;

@FunctionalInterface
public interface PipelineAnalyzer {

    AnalysisResult analyze(
        List<LogEntry> logs,
        int consumers,
        int queueCapacity
    ) throws InterruptedException;
}