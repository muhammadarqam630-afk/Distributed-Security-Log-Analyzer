package com.dsla.desktop.ui;

import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DesktopPresentationTest {
    @Test void liveAlertsSortByNumericRisk() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var table = new LiveAlertTable();
            var time = java.time.LocalDateTime.parse("2026-12-10T09:00:00");
            var low = new com.dsla.streaming.MonitorAlert(1, time, new com.dsla.model.SecurityAlert("RULE", "alice", 1, "LOW", "low", 9));
            var high = new com.dsla.streaming.MonitorAlert(2, time, new com.dsla.model.SecurityAlert("RULE", "bob", 1, "HIGH", "high", 70));
            table.update(List.of(high, low));
            table.getRowSorter().toggleSortOrder(5);
            assertEquals(9, table.getValueAt(0, 5));
            assertEquals(70, table.getValueAt(1, 5));
        });
    }

    @Test void chartTooltipTracksTheDrawnRows() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var chart = new ChartPanel();
            chart.setSize(400, 180);
            chart.setBars(List.of(new ChartPanel.Bar("Distributed brute force", 9, java.awt.Color.RED, "9")), "Empty");
            var hover = new java.awt.event.MouseEvent(chart, java.awt.event.MouseEvent.MOUSE_MOVED, 0, 0, 100, 90, 0, false);
            assertEquals("Distributed brute force (9)", chart.getToolTipText(hover));
            chart.setBars(List.of(), "Empty");
            assertNull(chart.getToolTipText(hover));
        });
    }

    @Test void chartPublishesVisibleValuesForAssistiveTechnology() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var chart = new ChartPanel();
            chart.setBars(List.of(new ChartPanel.Bar("Failed sign-ins", 12, java.awt.Color.RED, "12")), "Empty");
            assertEquals("Failed sign-ins 12", chart.getAccessibleContext().getAccessibleDescription());
            chart.setBars(List.of(), "No data");
            assertEquals("No data", chart.getAccessibleContext().getAccessibleDescription());
        });
    }
}
