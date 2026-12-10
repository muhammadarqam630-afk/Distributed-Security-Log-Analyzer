package com.dsla.streaming;

import com.dsla.model.SecurityAlert;

import java.util.ArrayList;
import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/** A single-file monitor with queue backpressure and an immutable snapshot API. */
public final class LogMonitor implements AutoCloseable {
    private static final int READ_BYTES = 8192;
    private static final int MAX_LINE_BYTES = 8192;
    private static final int MAX_BATCH = 64;
    private final MonitorConfiguration config;
    private final Consumer<MonitorAlert> alerts;
    private final Consumer<MonitorEvent> events;
    private final ArrayBlockingQueue<StreamingCsvDecoder.Record> queue;
    private final CountDownLatch stopping = new CountDownLatch(1);
    private final CompletableFuture<Void> finished = new CompletableFuture<>();
    private final AtomicLong backpressureEvents = new AtomicLong();
    private final Thread producer = new Thread(this::readFile, "dsla-log-reader");
    private final Thread consumer = new Thread(this::analyze, "dsla-log-analysis");
    private volatile MonitorSnapshot snapshot = new MonitorSnapshot(0, 0, 0, 0, 0, 0, 0, 0, null);
    private volatile boolean producerDone;
    private volatile boolean sourcePresent;
    private Throwable producerFailure;

    private LogMonitor(MonitorConfiguration config, Consumer<MonitorAlert> alerts, Consumer<MonitorEvent> events) {
        this.config = Objects.requireNonNull(config);
        this.alerts = Objects.requireNonNull(alerts);
        this.events = Objects.requireNonNull(events);
        queue = new ArrayBlockingQueue<>(config.queueCapacity());
    }

    public static LogMonitor start(MonitorConfiguration config, Consumer<SecurityAlert> alerts) {
        Objects.requireNonNull(alerts);
        return startWithEvents(config, event -> alerts.accept(event.alert()));
    }

    public static LogMonitor startWithEvents(MonitorConfiguration config, Consumer<MonitorAlert> alerts) {
        return startWithEvents(config, alerts, event -> {});
    }

    public static LogMonitor startWithEvents(MonitorConfiguration config, Consumer<MonitorAlert> alerts,
                                             Consumer<MonitorEvent> events) {
        var monitor = new LogMonitor(config, alerts, events);
        monitor.producer.start();
        monitor.consumer.start();
        return monitor;
    }

    public MonitorSnapshot snapshot() {
        return snapshot;
    }

    public int queuedRecords() {
        return queue.size();
    }

    public boolean sourcePresent() { return sourcePresent; }

    public long backpressureEvents() {
        return backpressureEvents.get();
    }

    public CompletionStage<Void> completion() {
        return finished.minimalCompletionStage();
    }

    public void requestStop() {
        stopping.countDown();
    }

    @Override
    public void close() {
        requestStop();
        if (Thread.currentThread() != consumer) {
            finished.join();
        }
    }

    private void readFile() {
        var decoder = new StreamingCsvDecoder();
        try (var follower = new LogFileFollower(config.path(), READ_BYTES, MAX_LINE_BYTES,
                config.startPosition())) {
            while (stopping.getCount() != 0) {
                int bytes = follower.poll(line -> {
                    var record = decoder.decode(line);
                    if (!record.header()) {
                        enqueue(record);
                    }
                }, () -> enqueue(new StreamingCsvDecoder.Record(null, false)));
                sourcePresent = follower.sourcePresent();
                if (bytes == 0) {
                    stopping.await(config.pollInterval().toMillis(), TimeUnit.MILLISECONDS);
                }
            }
        } catch (Throwable failure) {
            producerFailure = failure;
        } finally {
            producerDone = true;
        }
    }

    private void enqueue(StreamingCsvDecoder.Record record) {
        if (queue.offer(record)) {
            return;
        }
        backpressureEvents.incrementAndGet();
        try {
            queue.put(record);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new CancellationException("Log reader interrupted");
        }
    }

    private void analyze() {
        var detector = new LiveThreatAnalyzer(config.threshold(), config.window(), config.retainedEvents(),
                config.correlationWindows(), config.loginHours());
        var statistics = new LiveStatistics(config.window(), config.retainedEvents());
        var rules = Executors.newFixedThreadPool(3);
        var batch = new ArrayList<StreamingCsvDecoder.Record>(MAX_BATCH);
        long alertSequence = 0;
        Throwable terminalFailure = null;
        try {
            while (!producerDone || !queue.isEmpty()) {
                var record = queue.poll(50, TimeUnit.MILLISECONDS);
                if (record == null) {
                    continue;
                }
                batch.add(record);
                queue.drainTo(batch, MAX_BATCH - 1);
                var attempts = batch.stream().filter(item -> !item.invalid())
                        .map(StreamingCsvDecoder.Record::attempt).toList();
                var results = detector.acceptBatch(attempts,
                        attempts.size() < 2 ? Runnable::run : rules).iterator();
                var pendingAlerts = new ArrayList<MonitorAlert>();
                for (var item : batch) {
                    if (item.invalid()) {
                        statistics.recordInvalid();
                    } else {
                        var result = results.next();
                        statistics.accept(item.attempt(), result);
                        events.accept(new MonitorEvent(item.attempt(), result.late()));
                        for (var alert : result.alerts()) {
                            pendingAlerts.add(new MonitorAlert(++alertSequence, item.attempt().timestamp(), alert));
                        }
                    }
                }
                snapshot = statistics.snapshot(detector.capacityEvictions());
                pendingAlerts.forEach(alerts);
                batch.clear();
            }
            terminalFailure = producerFailure;
        } catch (Throwable failure) {
            terminalFailure = failure;
            requestStop();
            producer.interrupt();
            try {
                producer.join();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                failure.addSuppressed(interrupted);
            }
        } finally {
            rules.shutdownNow();
            if (terminalFailure == null) {
                finished.complete(null);
            } else {
                finished.completeExceptionally(terminalFailure);
            }
        }
    }
}
