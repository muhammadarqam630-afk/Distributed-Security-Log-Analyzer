package com.dsla.desktop.ui;

import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DesktopPresentationTest {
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
