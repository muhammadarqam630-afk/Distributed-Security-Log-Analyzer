
package com.dsla.producerconsumer;

import com.dsla.model.LogEntry;
import com.dsla.detection.GlobalThreatAnalysis;
import com.dsla.model.AnalysisResult;
import com.dsla.sequential.SequentialAnalyzer;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class ProducerConsumerAnalyzer {

    public enum BufferMode {

        MANUAL,
        BLOCKING_QUEUE
    }

    private final int consumerCount;

    private final int queueCapacity;

    private final BufferMode mode;

    public ProducerConsumerAnalyzer(
            int consumerCount,
            int queueCapacity) {

        this(
                consumerCount,
                queueCapacity,
                BufferMode.BLOCKING_QUEUE
        );
    }

    public ProducerConsumerAnalyzer(
            int consumerCount,
            int queueCapacity,
            BufferMode mode) {

        if (consumerCount < 1) {

            throw new IllegalArgumentException(
                    "Consumer count must be positive"
            );
        }

        if (queueCapacity < 1) {

            throw new IllegalArgumentException(
                    "Queue capacity must be positive"
            );
        }

        this.consumerCount = consumerCount;

        this.queueCapacity = queueCapacity;

        this.mode = Objects.requireNonNull(mode);
    }

    private LogBuffer createBuffer() {

        return switch (mode) {

            case MANUAL ->
                    new ManualBoundedBuffer(queueCapacity);

            case BLOCKING_QUEUE ->
                    new BlockingQueueBuffer(queueCapacity);
        };
    }

    public ProducerConsumerResult analyzeStatistics(
            List<LogEntry> logs)
            throws InterruptedException {

        return analyzeStatistics(logs, false);
    }

    private ProducerConsumerResult analyzeStatistics(List<LogEntry> logs, boolean validateFields)
            throws InterruptedException {

        List<LogEntry> snapshot =
                List.copyOf(logs);

        LogBuffer buffer = createBuffer();

        LogProducer producer =
                new LogProducer(
                        snapshot,
                        buffer,
                        consumerCount
                );

        List<LogConsumer> consumers =
                new ArrayList<>();

        List<WorkerCoordinator.NamedTask> tasks =
                new ArrayList<>();

        for (int i = 0; i < consumerCount; i++) {

            LogConsumer consumer =
                    new LogConsumer(i, buffer, validateFields);

            consumers.add(consumer);

            tasks.add(
                    new WorkerCoordinator.NamedTask(
                            "dsla-consumer-" + i,
                            consumer::consume
                    )
            );
        }

        tasks.add(
                new WorkerCoordinator.NamedTask(
                        "dsla-producer",
                        producer::produce
                )
        );

        WorkerCoordinator.execute(tasks);

        List<ConsumerResult> results =
                new ArrayList<>();

        for (LogConsumer consumer : consumers) {

            results.add(consumer.getResult());
        }

        if (buffer.size() != 0) {

            throw new IllegalStateException(
                    "Queue not empty after worker shutdown"
            );
        }

        return ProducerConsumerResult.merge(
                snapshot.size(),
                producer.getProducedCount(),
                results
        );
    }

    public AnalysisResult analyze(
            List<LogEntry> logs)
            throws InterruptedException {

        ProducerConsumerResult result =
                analyzeStatistics(logs);

        if (Thread.currentThread().isInterrupted()) {

            throw new InterruptedException();
        }

        return new SequentialAnalyzer()
                .analyze(result.orderedRecords());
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

        ProducerConsumerResult result =
                analyzeStatistics(logs);

        if (Thread.currentThread().isInterrupted()) {

            throw new InterruptedException();
        }

       return new SequentialAnalyzer(failureThreshold)
        .analyze(result.orderedRecords());
    }

    public AnalysisResult analyzeSecurity(List<LogEntry> logs, int readerInvalid, int failureThreshold)
            throws InterruptedException {
        var merged = analyzeStatistics(logs, true);
        return GlobalThreatAnalysis.finish(merged.orderedRecords(), readerInvalid, merged.successfulLogins(),
                merged.failedLogins(), merged.failuresByIp(), merged.failuresByUsername(), failureThreshold);
    }

    public int getConsumerCount() {

        return consumerCount;
    }

    public int getQueueCapacity() {

        return queueCapacity;
    }

    public BufferMode getMode() {

        return mode;
    }
}
