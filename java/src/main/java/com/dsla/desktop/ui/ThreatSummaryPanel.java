package com.dsla.desktop.ui;

import com.dsla.desktop.backend.ReportSnapshot;

import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/** Groups reported findings by target without adding together overlapping failed logins. */
final class ThreatSummaryPanel extends JTabbedPane {
    private static final class TargetFindings {
        final Map<String, Integer> rules = new TreeMap<>();
        Integer highestRisk;

        void add(ReportSnapshot.Alert alert) {
            rules.merge(alert.rule(), 1, Integer::sum);
            alert.riskScore().ifPresent(score -> highestRisk = highestRisk == null
                    ? score : Math.max(score, highestRisk));
        }
    }
    private final DefaultTableModel accounts = model("Account");
    private final DefaultTableModel addresses = model("IP address");

    ThreatSummaryPanel() {
        this(null);
    }

    ThreatSummaryPanel(Consumer<String> openAlerts) {
        addTab("Suspicious accounts", table(accounts, openAlerts));
        addTab("IP threat summary", table(addresses, openAlerts));
    }

    void update(ReportSnapshot snapshot) {
        var accountFindings = new TreeMap<String, TargetFindings>();
        var addressFindings = new TreeMap<String, TargetFindings>();
        for (var alert : snapshot.alerts()) {
            alert.target().ifPresent(target -> {
                switch (alert.rule()) {
                    case "TARGETED_ACCOUNT", "DISTRIBUTED_BRUTE_FORCE", "UNUSUAL_LOGIN_TIME" ->
                            record(accountFindings, target, alert);
                    case "SUSPICIOUS_IP", "PASSWORD_SPRAY" ->
                            record(addressFindings, target, alert);
                    case "BRUTE_FORCE_BURST", "SUCCESS_AFTER_FAILURES" -> {
                        int split = target.indexOf(" | ");
                        if (split > 0 && split + 3 < target.length()) {
                            record(addressFindings, target.substring(0, split), alert);
                            record(accountFindings, target.substring(split + 3), alert);
                        }
                    }
                    default -> { }
                }
            });
        }
        fill(accounts, accountFindings);
        fill(addresses, addressFindings);
    }

    private static void record(Map<String, TargetFindings> findings, String target, ReportSnapshot.Alert alert) {
        findings.computeIfAbsent(target, key -> new TargetFindings()).add(alert);
    }

    private static void fill(DefaultTableModel model, Map<String, TargetFindings> findings) {
        model.setRowCount(0);
        findings.forEach((target, profile) -> {
            var rules = profile.rules;
            int count = rules.values().stream().mapToInt(Integer::intValue).sum();
            String breakdown = String.join(", ", rules.entrySet().stream()
                    .map(entry -> entry.getKey() + " (" + entry.getValue() + ")").toList());
            model.addRow(new Object[]{target, count, breakdown, profile.highestRisk});
        });
    }

    private static DefaultTableModel model(String entity) {
        return new DefaultTableModel(new String[]{entity, "Alert count", "Detection rules", "Highest risk"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
            @Override public Class<?> getColumnClass(int column) {
                return column == 1 || column == 3 ? Integer.class : String.class;
            }
        };
    }

    private static java.awt.Component table(DefaultTableModel model, Consumer<String> openAlerts) {
        JTable table = new JTable(model);
        Theme.table(table);
        table.getRowSorter().setSortKeys(List.of(
                new RowSorter.SortKey(1, SortOrder.DESCENDING),
                new RowSorter.SortKey(3, SortOrder.DESCENDING),
                new RowSorter.SortKey(0, SortOrder.ASCENDING)));
        table.getColumnModel().getColumn(2).setPreferredWidth(500);
        var scroll = Theme.scroll(table);
        if (openAlerts == null) return scroll;
        var panel = new JPanel(new BorderLayout());
        var investigate = Theme.button("Search alerts for selected target", false);
        investigate.setEnabled(false);
        table.getSelectionModel().addListSelectionListener(event -> investigate.setEnabled(table.getSelectedRow() >= 0));
        investigate.addActionListener(event -> {
            int selected = table.getSelectedRow();
            if (selected >= 0) openAlerts.accept((String) model.getValueAt(table.convertRowIndexToModel(selected), 0));
        });
        panel.add(scroll, BorderLayout.CENTER);
        panel.add(Theme.flow(investigate), BorderLayout.SOUTH);
        return panel;
    }
}
