package com.dsla.desktop.ui;

import com.dsla.desktop.backend.ReportSnapshot;

import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.util.Map;
import java.util.TreeMap;

/** Groups reported findings by target without adding together overlapping failed logins. */
final class ThreatSummaryPanel extends JTabbedPane {
    private final DefaultTableModel accounts = model("Account");
    private final DefaultTableModel addresses = model("IP address");

    ThreatSummaryPanel() {
        addTab("Suspicious accounts", table(accounts));
        addTab("IP threat summary", table(addresses));
    }

    void update(ReportSnapshot snapshot) {
        var accountFindings = new TreeMap<String, Map<String, Integer>>();
        var addressFindings = new TreeMap<String, Map<String, Integer>>();
        for (var alert : snapshot.alerts()) {
            alert.target().ifPresent(target -> {
                switch (alert.rule()) {
                    case "TARGETED_ACCOUNT", "DISTRIBUTED_BRUTE_FORCE", "UNUSUAL_LOGIN_TIME" ->
                            record(accountFindings, target, alert.rule());
                    case "SUSPICIOUS_IP", "PASSWORD_SPRAY" ->
                            record(addressFindings, target, alert.rule());
                    case "BRUTE_FORCE_BURST", "SUCCESS_AFTER_FAILURES" -> {
                        int split = target.indexOf(" | ");
                        if (split > 0 && split + 3 < target.length()) {
                            record(addressFindings, target.substring(0, split), alert.rule());
                            record(accountFindings, target.substring(split + 3), alert.rule());
                        }
                    }
                    default -> { }
                }
            });
        }
        fill(accounts, accountFindings);
        fill(addresses, addressFindings);
    }

    private static void record(Map<String, Map<String, Integer>> findings, String target, String rule) {
        findings.computeIfAbsent(target, key -> new TreeMap<>()).merge(rule, 1, Integer::sum);
    }

    private static void fill(DefaultTableModel model, Map<String, Map<String, Integer>> findings) {
        model.setRowCount(0);
        findings.forEach((target, rules) -> {
            int count = rules.values().stream().mapToInt(Integer::intValue).sum();
            String breakdown = String.join(", ", rules.entrySet().stream()
                    .map(entry -> entry.getKey() + " (" + entry.getValue() + ")").toList());
            model.addRow(new Object[]{target, count, breakdown});
        });
    }

    private static DefaultTableModel model(String entity) {
        return new DefaultTableModel(new String[]{entity, "Alert count", "Detection rules"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
            @Override public Class<?> getColumnClass(int column) {
                return column == 1 ? Integer.class : String.class;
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
