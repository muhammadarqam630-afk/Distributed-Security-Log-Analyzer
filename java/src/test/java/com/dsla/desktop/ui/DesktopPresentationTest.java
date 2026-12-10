package com.dsla.desktop.ui;

import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DesktopPresentationTest {
    @Test void analysisFormKeepsDesktopEngineChoices() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var form = new AnalysisForm(java.nio.file.Path.of(".").toAbsolutePath());
            assertEquals(com.dsla.desktop.backend.Engine.MULTITHREADED, form.engine.getSelectedItem());
            assertEquals(com.dsla.desktop.backend.Engine.values().length, form.engine.getItemCount());
            form.engine.setSelectedItem(com.dsla.desktop.backend.Engine.ADVANCED_DETECTION);
            assertEquals(com.dsla.desktop.backend.Engine.ADVANCED_DETECTION, form.engine.getSelectedItem());
        });
    }

    @Test void liveEventsShowLateDispositionAndStayReadOnly() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var table = new LiveEventTable();
            var attempt = new com.dsla.parser.AuthenticationLogDecoder.Attempt(
                    java.time.LocalDateTime.parse("2026-12-10T09:00:00"), "192.0.2.1", "alice", "SUCCESS");
            table.update(List.of(new com.dsla.streaming.MonitorEvent(attempt, false),
                    new com.dsla.streaming.MonitorEvent(attempt, true)));
            assertEquals("Accepted", table.getValueAt(0, 4));
            assertEquals("Late", table.getValueAt(1, 4));
            assertFalse(table.isCellEditable(1, 2));
        });
    }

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
