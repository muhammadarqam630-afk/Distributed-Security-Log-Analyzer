package com.dsla.desktop.ui;

import com.dsla.model.SecurityAlert;
import com.dsla.streaming.MonitorAlert;
import org.junit.jupiter.api.Test;

import javax.swing.JComboBox;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LiveMonitorUiTest {
    @Test
    @SuppressWarnings("unchecked")
    void streamedAlertsRemainSearchableAfterARefresh() throws Exception {
        var time = LocalDateTime.parse("2026-12-10T09:00:00");
        var spray = new MonitorAlert(1, time, new SecurityAlert("PASSWORD_SPRAY", "192.0.2.1", 5, "HIGH", "Spray", 60));
        var login = new MonitorAlert(2, time, new SecurityAlert("UNUSUAL_LOGIN_TIME", "test[prod]", 0, "MEDIUM", "Time", 35));
        SwingUtilities.invokeAndWait(() -> {
            var table = new LiveAlertTable();
            var search = new JTextField("[prod]");
            var severity = new JComboBox<>(new String[]{"All", "MEDIUM"});
            severity.setSelectedIndex(1);
            var sorter = (TableRowSorter<TableModel>) table.getRowSorter();
            sorter.setRowFilter(LiveMonitorPanel.combinedFilter(search, severity, 2));
            table.update(List.of(spray, login));
            assertEquals(1, table.getRowCount());
            assertEquals(35, table.getValueAt(0, 5));
            table.mask(true);
            assertEquals(0, table.getRowCount());
            search.setText("[masked]");
            sorter.setRowFilter(LiveMonitorPanel.combinedFilter(search, severity, 2));
            assertEquals(1, table.getRowCount());
            assertEquals("[masked]", table.getValueAt(0, 4));
            table.update(List.of(spray));
            assertEquals(0, table.getRowCount());
        });
    }
}
