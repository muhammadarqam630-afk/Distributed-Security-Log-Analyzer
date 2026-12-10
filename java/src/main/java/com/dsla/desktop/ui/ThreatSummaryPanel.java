package com.dsla.desktop.ui;

import com.dsla.desktop.backend.ReportSnapshot;

import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.util.Map;
import java.util.TreeMap;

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
        addTab("Suspicious accounts", table(accounts));
        addTab("IP threat summary", table(addresses));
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

    private static javax.swing.JScrollPane table(DefaultTableModel model) {
        JTable table = new JTable(model);
        Theme.table(table);
        table.getColumnModel().getColumn(2).setPreferredWidth(500);
        return Theme.scroll(table);
    }
}
