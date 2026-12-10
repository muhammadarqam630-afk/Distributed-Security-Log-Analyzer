package com.dsla.desktop.ui;

import com.dsla.streaming.MonitorAlert;

import javax.swing.JTable;
import javax.swing.table.AbstractTableModel;
import java.util.List;

/** Live findings in delivery order, preserving numeric risk sorting. */
final class LiveAlertTable extends JTable {
    private final Alerts alerts = new Alerts();

    LiveAlertTable() {
        setModel(alerts);
        Theme.table(this);
        getAccessibleContext().setAccessibleName("Recent security alerts");
    }

    void update(List<MonitorAlert> rows) {
        if (alerts.rows.equals(rows)) return;
        alerts.rows = List.copyOf(rows);
        alerts.fireTableDataChanged();
    }

    void mask(boolean enabled) {
        alerts.masked = enabled;
        alerts.fireTableDataChanged();
    }

    private static final class Alerts extends AbstractTableModel {
        private final String[] columns = {"Sequence", "Event time", "Severity", "Rule", "Target", "Risk"};
        private List<MonitorAlert> rows = List.of();
        private boolean masked;

        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return columns.length; }
        @Override public String getColumnName(int column) { return columns[column]; }
        @Override public Class<?> getColumnClass(int column) {
            return column == 0 ? Long.class : column == 5 ? Integer.class : Object.class;
        }
        @Override public Object getValueAt(int row, int column) {
            MonitorAlert item = rows.get(row);
            var finding = item.alert();
            return switch (column) {
                case 0 -> item.sequence();
                case 1 -> item.eventTime();
                case 2 -> finding.getSeverity();
                case 3 -> finding.getRule();
                case 4 -> masked ? "[masked]" : finding.getTarget();
                case 5 -> finding.getRiskScore().isPresent() ? finding.getRiskScore().getAsInt() : null;
                default -> throw new IndexOutOfBoundsException();
            };
        }
    }
}
