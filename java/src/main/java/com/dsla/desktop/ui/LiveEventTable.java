package com.dsla.desktop.ui;

import com.dsla.streaming.MonitorEvent;

import javax.swing.JTable;
import javax.swing.table.AbstractTableModel;
import java.util.List;

/** Shows decoded authentication rows from the bounded desktop session. */
final class LiveEventTable extends JTable {
    private final Events events = new Events();

    LiveEventTable() {
        setModel(events);
        Theme.table(this);
        getAccessibleContext().setAccessibleName("Recent authentication events");
    }

    void update(List<MonitorEvent> rows) {
        if (events.rows.equals(rows)) return;
        events.rows = List.copyOf(rows);
        events.fireTableDataChanged();
    }

    void mask(boolean enabled) {
        events.masked = enabled;
        events.fireTableDataChanged();
    }

    private static final class Events extends AbstractTableModel {
        private final String[] columns = {"Time", "Source IP", "Account", "Status", "Window disposition"};
        private List<MonitorEvent> rows = List.of();
        private boolean masked;

        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return columns.length; }
        @Override public String getColumnName(int column) { return columns[column]; }
        @Override public Object getValueAt(int row, int column) {
            var event = rows.get(row);
            return switch (column) {
                case 0 -> event.attempt().timestamp();
                case 1 -> masked ? "[masked]" : event.attempt().ip();
                case 2 -> masked ? "[masked]" : event.attempt().username();
                case 3 -> event.attempt().status();
                case 4 -> event.late() ? "Late" : "Accepted";
                default -> throw new IndexOutOfBoundsException();
            };
        }
    }
}
