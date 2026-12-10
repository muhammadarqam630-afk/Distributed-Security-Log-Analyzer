package com.dsla.desktop.ui;

import com.dsla.desktop.backend.WorkerSnapshot;
import com.dsla.distributed.coordinator.WorkerHealthRegistry.State;

import javax.swing.JLabel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.util.HashMap;
import java.util.Map;

/** Desktop view of the local distributed coordinator and its registered workers. */
final class WorkerMonitorPanel extends JPanel {
    private final JLabel status = Theme.label("Run a local Java TCP analysis to monitor workers.", 13, false, Theme.MUTED);
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Worker", "Endpoint", "Availability", "Last heartbeat (UTC)", "Active tasks"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
        @Override public Class<?> getColumnClass(int column) {
            return column == 4 ? Integer.class : String.class;
        }
    };
    private final JTable table = new JTable(model);
    private final JProgressBar taskProgress = new JProgressBar();
    private final JLabel reliability = Theme.label("", 13, false, Theme.MUTED);
    private final JLabel notification = Theme.label("", 13, true, Theme.GOLD);
    private final Map<String, State> previousStates = new HashMap<>();
    private final JCheckBox autoRefresh = new JCheckBox("Auto-refresh", true);
    private final JButton refresh = Theme.button("Refresh now", false);
    private WorkerSnapshot latest;

    WorkerMonitorPanel() {
        super(new BorderLayout(0, 10));
        setOpaque(false);
        Theme.table(table);
        table.getAccessibleContext().setAccessibleName("Registered worker health");
        JPanel header = Theme.panel(new BorderLayout(0, 6));
        taskProgress.setStringPainted(true);
        taskProgress.setString("No schedule");
        taskProgress.getAccessibleContext().setAccessibleName("Completed tasks");
        header.add(status, BorderLayout.NORTH);
        header.add(taskProgress, BorderLayout.CENTER);
        header.add(reliability, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);
        add(Theme.scroll(table), BorderLayout.CENTER);
        add(Theme.flow(autoRefresh, refresh, notification), BorderLayout.SOUTH);
        refresh.setEnabled(false);
        refresh.addActionListener(event -> renderLatest());
        autoRefresh.addActionListener(event -> {
            if (autoRefresh.isSelected()) renderLatest();
        });
    }

    void reset() {
        model.setRowCount(0);
        status.setText("Waiting for the local coordinator.");
        taskProgress.setValue(0);
        taskProgress.setString("Waiting for tasks");
        reliability.setText("");
        notification.setText("");
        previousStates.clear();
        latest = null;
        refresh.setEnabled(false);
    }

    void update(WorkerSnapshot snapshot) {
        latest = snapshot;
        refresh.setEnabled(true);
        if (autoRefresh.isSelected()) renderLatest();
    }

    private void renderLatest() {
        if (latest == null) return;
        WorkerSnapshot snapshot = latest;
        var current = new HashMap<String, State>();
        for (var worker : snapshot.workers()) {
            current.put(worker.id(), worker.state());
            State previous = previousStates.get(worker.id());
            if (worker.state() == State.STALE && previous != State.STALE) {
                notification.setText("Worker unavailable: " + worker.id());
            } else if (worker.state() == State.HEALTHY && previous == State.STALE) {
                notification.setText("Worker available again: " + worker.id());
            }
        }
        for (String previous : previousStates.keySet()) {
            if (!current.containsKey(previous)) notification.setText("Worker disconnected: " + previous);
        }
        previousStates.clear();
        previousStates.putAll(current);
        model.setRowCount(0);
        for (var worker : snapshot.workers()) {
            model.addRow(new Object[]{worker.id(), worker.endpoint(), worker.state().name(),
                    worker.heartbeat().map(Object::toString).orElse("Pending"), worker.activeTasks()});
        }
        status.setText((snapshot.finished() ? "Final observation" : "Live observation")
                + " · " + snapshot.observedAt());
        var progress = snapshot.progress();
        taskProgress.setMaximum(Math.max(1, progress.total()));
        taskProgress.setValue(progress.completed());
        taskProgress.setString(progress.completed() + " / " + progress.total()
                + " tasks completed · " + progress.restored() + " restored from checkpoint");
        reliability.setText("Probe replies " + snapshot.successfulProbes() + " · Probe failures "
                + snapshot.failedProbes() + " · Failed task attempts " + progress.failures()
                + " · Retries " + progress.retries() + " · Worker reassignments " + progress.reassignments());
    }
}
