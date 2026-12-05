package com.dsla.benchmark.phase4;

import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;
import com.dsla.producerconsumer.ProducerConsumerAnalyzer;

import java.util.List;

public final class ProducerConsumerAdapter
        implements PipelineAnalyzer {

    @Override
    public AnalysisResult analyze(
            List<LogEntry> logs,
            int consumers,
            int queueCapacity)
            throws InterruptedException {

        ProducerConsumerAnalyzer analyzer =
                new ProducerConsumerAnalyzer(
                    consumers,
                    queueCapacity
                );

        return analyzer.analyze(logs, 5);
    }
}