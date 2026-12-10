package com.dsla.desktop.ui;

import com.dsla.desktop.backend.ReportSnapshot;
import java.io.IOException;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.List;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DesktopUiTest {
    @Test void workerMonitorCanPauseAndRefreshTheLatestAlert() throws Exception {
        var progress = new com.dsla.distributed.scheduler.DistributedScheduler.Progress(2, 1, 0, 1, 1, 0);
        var time = java.time.Instant.parse("2026-01-01T00:00:00Z");
        var worker = new com.dsla.desktop.backend.WorkerSnapshot.Worker("worker-1", "127.0.0.1:5001",
                com.dsla.distributed.coordinator.WorkerHealthRegistry.State.STALE,
                java.util.Optional.of(time.minusSeconds(10)), 0);
        var snapshot = new com.dsla.desktop.backend.WorkerSnapshot(time, List.of(worker), progress, 2, 1, false);
        SwingUtilities.invokeAndWait(() -> {
            var panel = new WorkerMonitorPanel();
            var footer = (javax.swing.JPanel) panel.getComponent(2);
            var automatic = (javax.swing.JCheckBox) footer.getComponent(0);
            var refresh = (javax.swing.JButton) footer.getComponent(1);
            var notification = (javax.swing.JLabel) footer.getComponent(2);
            automatic.doClick();
            panel.update(snapshot);
            assertEquals("", notification.getText());
            refresh.doClick();
            assertEquals("Worker unavailable: worker-1", notification.getText());
            panel.reset();
            assertFalse(refresh.isEnabled());
        });
    }
    @Test void threatFiltersCombineSeverityRuleAndSearch() throws Exception {
        var snapshot = new ReportSnapshot(2, 2, 0, 2, 0, 2, 1, List.of(
                new ReportSnapshot.Alert("HIGH", "PASSWORD_SPRAY",
                        "Target: 192.0.2.1 | Distinct accounts: 3 | Risk score: 65 | Spray"),
                new ReportSnapshot.Alert("HIGH", "TARGETED_ACCOUNT", "Target: alice")), "");
        SwingUtilities.invokeAndWait(() -> {
            var panel = new ThreatPanel();
            panel.update(snapshot);
            var controls = (javax.swing.JPanel) panel.getComponent(0);
            var filters = (javax.swing.JPanel) controls.getComponent(0);
            var actions = (javax.swing.JPanel) controls.getComponent(1);
            var search = (javax.swing.JTextField) filters.getComponent(1);
            var severity = (javax.swing.JComboBox<?>) filters.getComponent(2);
            var rule = (javax.swing.JComboBox<?>) filters.getComponent(3);
            var tabs = (javax.swing.JTabbedPane) panel.getComponent(1);
            var alerts = (javax.swing.JSplitPane) tabs.getComponentAt(0);
            var table = (JTable) ((JScrollPane) alerts.getTopComponent()).getViewport().getView();

            assertEquals(2, table.getRowCount());
            severity.setSelectedItem("LOW");
            assertEquals(0, table.getRowCount());
            severity.setSelectedItem("HIGH");
            rule.setSelectedItem("PASSWORD_SPRAY");
            assertEquals(1, table.getRowCount());
            search.setText("alice");
            assertEquals(0, table.getRowCount());
            search.setText("192.0.2.1");
            assertEquals(1, table.getRowCount());
            var scoredOnly = (javax.swing.JCheckBox) actions.getComponent(0);
            var clear = (javax.swing.JButton) actions.getComponent(1);
            clear.doClick();
            assertEquals(2, table.getRowCount());
            scoredOnly.doClick();
            assertEquals(1, table.getRowCount());
            assertEquals(65, table.getValueAt(0, 2));
            clear.doClick();
            assertEquals(2, table.getRowCount());
            assertFalse(scoredOnly.isSelected());
        });
    }
    @Test void threatSummariesGroupCombinedTargetsAndClearOnNextRun() throws Exception {
        var alerts = List.of(
                new ReportSnapshot.Alert("HIGH", "SUCCESS_AFTER_FAILURES",
                        "Target: 192.0.2.1 | alice | Failed attempts: 2 | Risk score: 70 | Recovery"),
                new ReportSnapshot.Alert("HIGH", "TARGETED_ACCOUNT",
                        "Target: alice | Failed attempts: 2 | Repeated failures"));
        var snapshot = new ReportSnapshot(3, 3, 1, 2, 0, 2, 1, alerts, "");
        SwingUtilities.invokeAndWait(() -> {
            var panel = new ThreatSummaryPanel();
            panel.update(snapshot);
            var accounts = (JTable) ((JScrollPane) panel.getComponentAt(0)).getViewport().getView();
            var addresses = (JTable) ((JScrollPane) panel.getComponentAt(1)).getViewport().getView();
            assertEquals("alice", accounts.getValueAt(0, 0));
            assertEquals(2, accounts.getValueAt(0, 1));
            assertEquals(70, accounts.getValueAt(0, 3));
            assertEquals("192.0.2.1", addresses.getValueAt(0, 0));
            assertEquals(1, addresses.getValueAt(0, 1));
            panel.update(new ReportSnapshot(0, 0, 0, 0, 0, 0, 0, List.of(), ""));
            assertEquals(0, accounts.getRowCount());
            assertEquals(0, addresses.getRowCount());
        });
    }
    @Test void csvSupportsQuotedCommaAndQuote()throws Exception {var c=CsvTable.parse("engine,detail\r\nMPI,\"a,b\"\r\nCUDA,\"a\"\"b\"\r\n");assertEquals(2,c.getRowCount());assertEquals("a,b",c.getValueAt(0,1));assertEquals("a\"b",c.getValueAt(1,1));}
    @Test void csvSupportsEmbeddedNewlineAndBom()throws Exception {var c=CsvTable.parse("\uFEFFengine,note\nMPI,\"line1\nline2\"\n");assertEquals("engine",c.getColumnName(0));assertEquals("line1\nline2",c.getValueAt(0,1));}
    @Test void csvRejectsWidthMismatch(){assertThrows(IOException.class,()->CsvTable.parse("a,b\n1,2,3\n"));}
    @Test void csvRejectsUnclosedQuote(){assertThrows(IOException.class,()->CsvTable.parse("a,b\n1,\"2"));}
    @Test void csvRejectsDuplicateHeaders(){assertThrows(IOException.class,()->CsvTable.parse("a,a\n1,2\n"));}
    @Test void csvRejectsTextAfterQuote(){assertThrows(IOException.class,()->CsvTable.parse("a,b\n1,\"x\"z\n"));}
    @Test void csvKeepsTrailingEmptyField()throws Exception {assertEquals("",CsvTable.parse("a,b\n1,").getValueAt(0,1));}
    @Test void chartPaintsZeroAndActualBarsOnEdt()throws Exception {SwingUtilities.invokeAndWait(()->{var chart=new ChartPanel();chart.setSize(400,220);var image=new BufferedImage(400,220,BufferedImage.TYPE_INT_RGB);var g=image.createGraphics();try{chart.paint(g);chart.setBars(List.of(new ChartPanel.Bar("Zero",0,Color.RED,"0"),new ChartPanel.Bar("Five",5,Color.GREEN,"5")),"Empty");chart.paint(g);}finally{g.dispose();}});}
}
