package com.dsla.desktop.ui;
import com.dsla.desktop.backend.*;
import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.List;

final class DashboardPanel extends JPanel {
    private final JLabel total=value(),success=value(),failed=value(),alerts=value(),source=Theme.label("No analysis loaded",14,true,Theme.MUTED),detail=Theme.label("Choose a CSV file and run an engine to view verified security findings.",13,false,Theme.MUTED);
    private final ChartPanel logins=new ChartPanel(),rules=new ChartPanel();
    private final JComboBox<String> threatGrouping = new JComboBox<>(
            new String[]{"Detection rule", "Severity", "Scored detection rules"});
    private ReportSnapshot lastSnapshot;
    DashboardPanel(Runnable newAnalysis){super(new BorderLayout(0,16));setOpaque(false);
        JPanel tiles=Theme.panel(new GridLayout(1,4,12,0));tiles.add(tile("TOTAL RECORDS",total,Theme.CYAN));tiles.add(tile("SUCCESSFUL LOGINS",success,Theme.GREEN));tiles.add(tile("FAILED LOGINS",failed,Theme.RED));tiles.add(tile("SECURITY ALERTS",alerts,Theme.GOLD));
        JPanel middle=Theme.panel(new GridLayout(1,2,14,0));middle.add(chart("Authentication results","Successful, failed and invalid records",logins));
        JPanel threats = chart("Security alerts", "Count of emitted alerts", rules);
        threatGrouping.getAccessibleContext().setAccessibleName("Group security alerts by");
        threatGrouping.addActionListener(event -> updateThreatChart());
        threats.add(threatGrouping, BorderLayout.SOUTH);
        middle.add(threats);
        JPanel info=Theme.card(new BorderLayout(8,8));JPanel texts=Theme.panel(new GridLayout(2,1,0,4));texts.setOpaque(false);texts.add(source);texts.add(detail);info.add(texts,BorderLayout.CENTER);JButton run=Theme.button("New analysis",true);run.addActionListener(e->newAnalysis.run());info.add(run,BorderLayout.EAST);
        JPanel body=Theme.panel(new BorderLayout(0,14));body.add(tiles,BorderLayout.NORTH);body.add(middle,BorderLayout.CENTER);body.add(info,BorderLayout.SOUTH);add(body,BorderLayout.CENTER);
    }
    private static JLabel value(){return Theme.label("—",32,true,Theme.TEXT);}
    private static JPanel tile(String name,JLabel value,Color color){JPanel p=Theme.card(new BorderLayout(0,8));p.add(Theme.label(name,11,true,Theme.MUTED),BorderLayout.NORTH);value.setForeground(color);p.add(value,BorderLayout.CENTER);return p;}
    private static JPanel chart(String title,String description,ChartPanel chart){JPanel p=Theme.card(new BorderLayout(0,10));JPanel head=Theme.panel(new GridLayout(2,1,0,4));head.setOpaque(false);head.add(Theme.label(title,19,true,Theme.TEXT));head.add(Theme.label(description,12,false,Theme.MUTED));p.add(head,BorderLayout.NORTH);p.add(chart,BorderLayout.CENTER);return p;}
    void update(RunController.Result result){var s=result.snapshot();total.setText(fmt(s.total()));success.setText(fmt(s.successful()));failed.setText(fmt(s.failed()));alerts.setText(fmt(s.alertCount()));source.setText("Verified · "+result.engine()+" · "+fmt(s.total())+" records");detail.setText(String.format(Locale.ROOT,"%d invalid records | Engine report: %.3f ms | Child run: %.1f ms",s.invalid(),s.analysisMillis(),result.wallMillis()));
        logins.setBars(List.of(new ChartPanel.Bar("Successful",s.successful(),Theme.GREEN,fmt(s.successful())),new ChartPanel.Bar("Failed",s.failed(),Theme.RED,fmt(s.failed())),new ChartPanel.Bar("Invalid",s.invalid(),Theme.GOLD,fmt(s.invalid()))),"No records");
        lastSnapshot = s;
        updateThreatChart();
    }
    private void updateThreatChart() {
        if (lastSnapshot == null) return;
        boolean bySeverity = threatGrouping.getSelectedIndex() == 1;
        Map<String, Long> groups = new TreeMap<>();
        if (bySeverity) {
            for (var alert : lastSnapshot.alerts()) groups.merge(alert.severity(), 1L, Long::sum);
        } else if (threatGrouping.getSelectedIndex() == 2) {
            for (var alert : lastSnapshot.alerts()) {
                if (alert.riskScore().isPresent()) groups.merge(alert.rule(), 1L, Long::sum);
            }
        } else {
            groups.putAll(lastSnapshot.rules());
        }
        List<ChartPanel.Bar> bars = new ArrayList<>();
        Color[] ruleColors = {Theme.RED, Theme.GOLD, Theme.PURPLE, Theme.CYAN, Theme.GREEN};
        int colorIndex = 0;
        for (var group : groups.entrySet()) {
            Color color = bySeverity ? severityColor(group.getKey())
                    : ruleColors[colorIndex++ % ruleColors.length];
            bars.add(new ChartPanel.Bar(group.getKey(), group.getValue(), color, fmt(group.getValue())));
        }
        rules.setBars(bars, threatGrouping.getSelectedIndex() == 2
                ? "No scored detections in this run." : "No alerts detected by the configured rules.");
    }
    private static Color severityColor(String severity) {
        return switch (severity) {
            case "CRITICAL" -> Theme.PURPLE;
            case "HIGH" -> Theme.RED;
            case "MEDIUM" -> Theme.GOLD;
            default -> Theme.CYAN;
        };
    }
    private static String fmt(long n){return String.format(Locale.ROOT,"%,d",n);}
}
