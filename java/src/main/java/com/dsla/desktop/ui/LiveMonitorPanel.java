package com.dsla.desktop.ui;

import com.dsla.desktop.backend.LiveDesktopSession;
import com.dsla.streaming.MonitorConfiguration;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.Timer;
import javax.swing.SwingUtilities;
import javax.swing.RowFilter;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Hosts one live monitor. Swing changes are confined to the event dispatch thread. */
final class LiveMonitorPanel extends JPanel {
    private final Path root;
    private final JTextField source = Theme.text("");
    private final JLabel status = Theme.label("Choose an authentication CSV.", 13, false, Theme.MUTED);
    private final JLabel totals = Theme.label("No events processed", 13, true, Theme.TEXT);
    private final JLabel notification = Theme.label("", 13, true, Theme.GOLD);
    private final JLabel targets = Theme.label("", 13, false, Theme.MUTED);
    private final JLabel delivery = Theme.label("", 13, false, Theme.MUTED);
    private final JButton start = Theme.button("Start monitoring", true);
    private final JButton stop = Theme.button("Stop", false);
    private final JButton browse = Theme.button("Browse", false);
    private final JCheckBox pauseDisplay = new JCheckBox("Pause display");
    private final JCheckBox maskTargets = new JCheckBox("Mask identities");
    private final JComboBox<String> startPosition = new JComboBox<>(new String[]{"Read existing rows", "Follow new rows"});
    private final JSpinner threshold = new JSpinner(new SpinnerNumberModel(5, 1, 1000, 1));
    private final JSpinner windowSeconds = new JSpinner(new SpinnerNumberModel(60, 1, 3600, 1));
    private final JCheckBox expectedHours = new JCheckBox("Expected login hours 09:00–17:00");
    private final LiveEventTable events = new LiveEventTable();
    private final LiveAlertTable alerts = new LiveAlertTable();
    private final JTextField eventSearch = Theme.text("");
    private final JComboBox<String> eventStatus = new JComboBox<>(new String[]{"All statuses", "SUCCESS", "FAILED"});
    private final JTextField alertSearch = Theme.text("");
    private final JComboBox<String> alertSeverity = new JComboBox<>(
            new String[]{"All severities", "CRITICAL", "HIGH", "MEDIUM", "LOW"});
    private final ChartPanel windowChart = new ChartPanel();
    private final JLabel windowLabel = Theme.label("Accepted logins by event time", 13, true, Theme.TEXT);
    private final ChartPanel threatChart = new ChartPanel();
    private final JTabbedPane tabs = new JTabbedPane();
    private final Timer refresh = new Timer(250, event -> render());
    private LiveDesktopSession session;
    private boolean stopping;
    private long latestAlertSequence;

    LiveMonitorPanel(Path root) {
        super(new BorderLayout(0, 10));
        this.root = root;
        setOpaque(false);
        source.setColumns(28);
        source.getAccessibleContext().setAccessibleName("Authentication CSV file");
        eventSearch.setColumns(18);
        eventSearch.getAccessibleContext().setAccessibleName("Search recent authentication events");
        tabs.addTab("Authentication events", searchable(events, eventSearch, this::filterEvents, eventStatus));
        eventStatus.addActionListener(event -> filterEvents());
        eventStatus.getAccessibleContext().setAccessibleName("Filter authentication status");
        alertSearch.setColumns(18);
        alertSearch.getAccessibleContext().setAccessibleName("Search recent security alerts");
        alertSeverity.getAccessibleContext().setAccessibleName("Filter security alert severity");
        tabs.addTab("Security alerts", searchable(alerts, alertSearch, this::filterAlerts, alertSeverity));
        alertSeverity.addActionListener(event -> filterAlerts());
        var window = Theme.card(new BorderLayout(0, 8));
        window.add(windowLabel, BorderLayout.NORTH);
        window.add(windowChart, BorderLayout.CENTER);
        tabs.addTab("Window activity", window);
        var threats = Theme.card(new BorderLayout(0, 8));
        threats.add(Theme.label("Recent security alerts by severity", 13, true, Theme.TEXT), BorderLayout.NORTH);
        threats.add(threatChart, BorderLayout.CENTER);
        tabs.addTab("Threat activity", threats);
        var controls = Theme.panel(new java.awt.GridLayout(3, 1));
        controls.add(Theme.flow(source, browse, startPosition, maskTargets));
        maskTargets.addActionListener(event -> {
            events.mask(maskTargets.isSelected());
            alerts.mask(maskTargets.isSelected());
        });
        JLabel thresholdLabel = Theme.label("Failure threshold", 13, false, Theme.MUTED);
        thresholdLabel.setLabelFor(threshold);
        controls.add(Theme.flow(start, stop, pauseDisplay));
        JLabel windowSetting = Theme.label("Detection window (seconds)", 13, false, Theme.MUTED);
        windowSetting.setLabelFor(windowSeconds);
        controls.add(Theme.flow(thresholdLabel, threshold, windowSetting, windowSeconds, expectedHours));
        add(controls, BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
        var footer = Theme.panel(new BorderLayout(0, 6));
        footer.add(totals, BorderLayout.NORTH);
        footer.add(Theme.flow(notification, targets), BorderLayout.CENTER);
        footer.add(Theme.flow(status, delivery), BorderLayout.SOUTH);
        add(footer, BorderLayout.SOUTH);
        browse.addActionListener(event -> chooseFile());
        start.addActionListener(event -> start());
        stop.addActionListener(event -> requestStop());
        stop.setEnabled(false);
        pauseDisplay.setEnabled(false);
        pauseDisplay.setToolTipText("Pause screen updates while ingestion and detection continue.");
        pauseDisplay.addActionListener(event -> render());
    }

    private static JPanel searchable(javax.swing.JTable table, JTextField search, Runnable update,
                                     javax.swing.JComponent extra) {
        var panel = Theme.panel(new BorderLayout(0, 4));
        panel.add(Theme.flow(Theme.label("Search", 13, false, Theme.MUTED), search, extra), BorderLayout.NORTH);
        panel.add(Theme.scroll(table), BorderLayout.CENTER);
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent event) { update.run(); }
            @Override public void removeUpdate(DocumentEvent event) { update.run(); }
            @Override public void changedUpdate(DocumentEvent event) { update.run(); }
        });
        return panel;
    }

    @SuppressWarnings("unchecked")
    private void filterEvents() {
        var sorter = (TableRowSorter<TableModel>) events.getRowSorter();
        sorter.setRowFilter(combinedFilter(eventSearch, eventStatus, 3));
    }

    @SuppressWarnings("unchecked")
    private void filterAlerts() {
        var sorter = (TableRowSorter<TableModel>) alerts.getRowSorter();
        sorter.setRowFilter(combinedFilter(alertSearch, alertSeverity, 2));
    }

    static RowFilter<TableModel, Integer> combinedFilter(JTextField search, JComboBox<String> choice, int column) {
        var filters = new java.util.ArrayList<RowFilter<TableModel, Integer>>();
        String query = search.getText().strip();
        if (!query.isEmpty()) filters.add(RowFilter.regexFilter("(?iu)" + java.util.regex.Pattern.quote(query)));
        if (choice.getSelectedIndex() > 0) {
            filters.add(RowFilter.regexFilter("^" + java.util.regex.Pattern.quote((String) choice.getSelectedItem()) + "$", column));
        }
        return filters.isEmpty() ? null : RowFilter.andFilter(filters);
    }

    private void chooseFile() {
        var chooser = new JFileChooser(root.toFile());
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            source.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    void smokeStart(Path file) {
        source.setText(file.toString());
        threshold.setValue(2);
        start.doClick();
    }

    int smokeShowAlerts() {
        tabs.setSelectedIndex(1);
        return alerts.getRowCount();
    }

    int visibleEventCount() {
        return events.getRowCount();
    }

    private void start() {
        if (session != null) return;
        Path path;
        try {
            threshold.commitEdit();
            windowSeconds.commitEdit();
            if (source.getText().isBlank()) throw new IllegalArgumentException();
            path = root.resolve(source.getText().strip()).normalize();
            if (!Files.isRegularFile(path)) throw new IllegalArgumentException();
        } catch (IllegalArgumentException | java.text.ParseException invalid) {
            status.setText("Choose an existing authentication CSV and valid failure threshold.");
            return;
        }
        events.update(List.of());
        alerts.update(List.of());
        totals.setText("No events processed");
        notification.setText("");
        targets.setText("");
        delivery.setText("");
        latestAlertSequence = 0;
        windowChart.setBars(List.of(), "Waiting for authentication events.");
        threatChart.setBars(List.of(), "Waiting for security alerts.");
        var defaults = MonitorConfiguration.defaults(path);
        var position = startPosition.getSelectedIndex() == 0
                ? MonitorConfiguration.StartPosition.BEGINNING : MonitorConfiguration.StartPosition.END;
        var hours = expectedHours.isSelected() ? new com.dsla.detection.LoginHours(
                java.time.LocalTime.of(9, 0), java.time.LocalTime.of(17, 0)) : null;
        var window = java.time.Duration.ofSeconds((Integer) windowSeconds.getValue());
        windowLabel.setText("Accepted logins in the " + window.toSeconds() + "-second event-time window");
        var opened = new LiveDesktopSession(new MonitorConfiguration(path, (Integer) threshold.getValue(), window,
                defaults.retainedEvents(), defaults.queueCapacity(), defaults.pollInterval(),
                com.dsla.detection.DetectionWindows.uniform(window), position, hours));
        session = opened;
        stopping = false;
        start.setEnabled(false);
        stop.setEnabled(true);
        pauseDisplay.setEnabled(true);
        source.setEnabled(false);
        browse.setEnabled(false);
        startPosition.setEnabled(false);
        threshold.setEnabled(false);
        windowSeconds.setEnabled(false);
        expectedHours.setEnabled(false);
        status.setText("Starting file monitor.");
        refresh.start();
        opened.completion().whenComplete((ignored, failure) ->
                SwingUtilities.invokeLater(() -> finished(opened, failure)));
    }

    void requestStop() {
        if (session != null) {
            stopping = true;
            stop.setEnabled(false);
            status.setText("Stopping after queued events are processed.");
            session.requestStop();
        }
    }

    private void finished(LiveDesktopSession finished, Throwable failure) {
        if (session != finished) return;
        refresh.stop();
        pauseDisplay.setSelected(false);
        render();
        session = null;
        start.setEnabled(true);
        stop.setEnabled(false);
        source.setEnabled(true);
        browse.setEnabled(true);
        startPosition.setEnabled(true);
        threshold.setEnabled(true);
        windowSeconds.setEnabled(true);
        expectedHours.setEnabled(true);
        pauseDisplay.setEnabled(false);
        status.setText(failure == null ? "Monitoring stopped." : "Monitoring stopped after a file or processing error.");
    }

    private void render() {
        if (session == null) return;
        var view = session.snapshot();
        delivery.setText("Queue " + view.queueSize() + " · Backpressure " + view.backpressure()
                + " · Capacity evictions " + view.statistics().capacityEvictions()
                + " · Recent rows per table capped at " + LiveDesktopSession.DISPLAY_LIMIT);
        if (!stopping) {
            status.setText(view.sourcePresent() ? "Following the selected file." : "Waiting for the selected file.");
            status.setForeground(view.sourcePresent() ? Theme.GREEN : Theme.GOLD);
        }
        if (pauseDisplay.isSelected()) {
            status.setText("Display paused. File monitoring continues.");
            return;
        }
        var stats = view.statistics();
        windowChart.setBars(List.of(
                new ChartPanel.Bar("Successful", stats.windowSuccessful(), Theme.GREEN, Integer.toString(stats.windowSuccessful())),
                new ChartPanel.Bar("Failed", stats.windowFailed(), Theme.RED, Integer.toString(stats.windowFailed()))),
                "No accepted events in the window.");
        totals.setText("Accepted logins " + (stats.successful() + stats.failed()) + " · Successful "
                + stats.successful() + " · Failed " + stats.failed() + " · Invalid " + stats.invalid()
                + " · Late " + stats.late() + " · Alerts " + stats.alerts());
        events.update(view.events());
        alerts.update(view.alerts());
        updateTargets(view.alerts());
        var severities = new java.util.TreeMap<String, Long>();
        for (var alert : view.alerts()) severities.merge(alert.alert().getSeverity(), 1L, Long::sum);
        threatChart.setBars(severities.entrySet().stream().map(entry -> new ChartPanel.Bar(entry.getKey(),
                entry.getValue(), Theme.GOLD, entry.getValue().toString())).toList(), "No recent security alerts.");
        if (!view.alerts().isEmpty()) {
            var newest = view.alerts().get(view.alerts().size() - 1);
            if (newest.sequence() > latestAlertSequence) {
                long newAlerts = newest.sequence() - latestAlertSequence;
                latestAlertSequence = newest.sequence();
                notification.setText("New alerts " + newAlerts + " · Latest "
                        + newest.alert().getSeverity() + " " + newest.alert().getRule());
            }
        }
    }

    private void updateTargets(List<com.dsla.streaming.MonitorAlert> observations) {
        var sources = new java.util.HashSet<String>();
        var accounts = new java.util.HashSet<String>();
        for (var observation : observations) {
            var alert = observation.alert();
            String target = alert.getTarget();
            switch (alert.getRule()) {
                case "PASSWORD_SPRAY" -> sources.add(target);
                case "DISTRIBUTED_BRUTE_FORCE", "UNUSUAL_LOGIN_TIME" -> accounts.add(target);
                case "BRUTE_FORCE_BURST", "SUCCESS_AFTER_FAILURES" -> {
                    int split = target.indexOf(" | ");
                    if (split > 0) {
                        sources.add(target.substring(0, split));
                        accounts.add(target.substring(split + 3));
                    }
                }
                default -> { }
            }
        }
        targets.setText("Recent alert targets · Source IPs " + sources.size() + " · Accounts " + accounts.size());
    }
}
