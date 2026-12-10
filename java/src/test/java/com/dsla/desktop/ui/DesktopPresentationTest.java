package com.dsla.desktop.ui;

import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DesktopPresentationTest {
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
