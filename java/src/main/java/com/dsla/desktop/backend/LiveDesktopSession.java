package com.dsla.desktop.backend;

import com.dsla.streaming.LogMonitor;
import com.dsla.streaming.MonitorAlert;
import com.dsla.streaming.MonitorConfiguration;
import com.dsla.streaming.MonitorEvent;
import com.dsla.streaming.MonitorSnapshot;

import java.util.ArrayDeque;
import java.util.List;

/** Keeps bounded recent rows independently of cumulative detector statistics. */
public final class LiveDesktopSession {
    public static final int DISPLAY_LIMIT = 500;
    private final ArrayDeque<MonitorAlert> alerts = new ArrayDeque<>();
    private final ArrayDeque<MonitorEvent> events = new ArrayDeque<>();
    private final LogMonitor monitor;

    public record View(MonitorSnapshot statistics, List<MonitorAlert> alerts, List<MonitorEvent> events,
                       boolean sourcePresent, int queueSize, long backpressure) {}

    public LiveDesktopSession(MonitorConfiguration configuration) {
        monitor = LogMonitor.startWithEvents(configuration, this::recordAlert, this::recordEvent);
    }

    private synchronized void recordAlert(MonitorAlert alert) { append(alerts, alert); }
    private synchronized void recordEvent(MonitorEvent event) { append(events, event); }

    private static <T> void append(ArrayDeque<T> rows, T value) {
        if (rows.size() == DISPLAY_LIMIT) rows.removeFirst();
        rows.addLast(value);
    }

    public synchronized View snapshot() {
        return new View(monitor.snapshot(), List.copyOf(alerts), List.copyOf(events),
                monitor.sourcePresent(), monitor.queuedRecords(), monitor.backpressureEvents());
    }

    public void requestStop() { monitor.requestStop(); }

    public java.util.concurrent.CompletionStage<Void> completion() { return monitor.completion(); }
}
