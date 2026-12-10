package com.dsla.desktop.ui;
import com.dsla.desktop.backend.ReportSnapshot;
import com.dsla.detection.AlertSeverity;
import javax.swing.*;
import javax.swing.event.*;
import java.util.List;
import javax.swing.table.*;
import java.awt.*;
import java.util.*;

final class ThreatPanel extends JPanel {
    private static final String ALL_RULES = "All detection rules";
    private static final String ALL_SEVERITIES = "All severities";
    private final JCheckBox scoredOnly = new JCheckBox("Scored alerts only");
    private final JComboBox<String> rule = new JComboBox<>(new String[]{ALL_RULES});
    private final DefaultTableModel model=new DefaultTableModel(new String[]{"Severity","Rule","Risk score","Details"},0){@Override public Class<?> getColumnClass(int column){return column==2?Integer.class:String.class;}@Override public boolean isCellEditable(int r,int c){return false;}};
    private final JTabbedPane views = new JTabbedPane();
    private final ThreatSummaryPanel summaries = new ThreatSummaryPanel(this::investigateTarget);
    private final JTable table=new JTable(model);private final JTextField search=Theme.text("");private final JComboBox<String> severity=new JComboBox<>(new String[]{"All severities"});private final JLabel count=Theme.label("No analysis loaded",13,false,Theme.MUTED);private final JTextArea detail=Theme.area();
    ThreatPanel(){super(new BorderLayout(0,12));setOpaque(false);Theme.table(table);table.getColumnModel().getColumn(0).setPreferredWidth(90);table.getColumnModel().getColumn(1).setPreferredWidth(210);table.getColumnModel().getColumn(2).setPreferredWidth(100);table.getColumnModel().getColumn(3).setPreferredWidth(620);table.getColumnModel().getColumn(2).setHeaderRenderer((t,value,selected,focused,row,column)->{ JComponent header=(JComponent)t.getTableHeader().getDefaultRenderer().getTableCellRendererComponent(t,value,selected,focused,row,column);header.setToolTipText("Detection score from 0 to 100. Legacy alerts may have no score.");return header; });
        search.setColumns(17);search.getAccessibleContext().setAccessibleName("Filter threats by text");detail.setLineWrap(true);detail.setWrapStyleWord(true);detail.setRows(4);JSplitPane split=new JSplitPane(JSplitPane.VERTICAL_SPLIT,Theme.scroll(table),Theme.scroll(detail));split.setResizeWeight(.82);split.setBorder(null);views.addTab("Alerts",split);views.addTab("Target summaries",summaries);
        severity.getAccessibleContext().setAccessibleName("Filter alerts by severity");
        rule.getAccessibleContext().setAccessibleName("Filter alerts by detection rule");
        JButton clear = Theme.button("Clear filters", false);
        clear.addActionListener(event -> {
            search.setText("");
            severity.setSelectedItem(ALL_SEVERITIES);
            rule.setSelectedItem(ALL_RULES);
            scoredOnly.setSelected(false);
            filter();
            search.requestFocusInWindow();
        });
        JPanel controls = Theme.panel(new GridLayout(2, 1));
        controls.add(Theme.flow(Theme.label("Filter", 13, true, Theme.MUTED), search, severity, rule));
        controls.add(Theme.flow(scoredOnly, clear, count));
        add(controls, BorderLayout.NORTH);
        add(views, BorderLayout.CENTER);
        JLabel riskGuide = Theme.label("Risk score 0–100  |  Low 0–29  ·  Medium 30–59  ·  High 60–84  ·  Critical 85–100",
                12, false, Theme.MUTED);
        riskGuide.setToolTipText("The score comes from the matched detection rule. Legacy alerts may have no score.");
        add(riskGuide, BorderLayout.SOUTH);
        scoredOnly.addActionListener(event -> filter());
        table.getColumnModel().getColumn(0).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable source, Object value,
                    boolean selected, boolean focused, int row, int column) {
                super.getTableCellRendererComponent(source, value, selected, focused, row, column);
                if (!selected && value instanceof String level) {
                    setForeground(switch (level) {
                        case "CRITICAL" -> Theme.PURPLE;
                        case "HIGH" -> Theme.RED;
                        case "MEDIUM" -> Theme.GOLD;
                        case "LOW" -> Theme.CYAN;
                        default -> source.getForeground();
                    });
                }
                return this;
            }
        });
        rule.addActionListener(event -> filter());
        search.getDocument().addDocumentListener(new DocumentListener(){public void insertUpdate(DocumentEvent e){filter();}public void removeUpdate(DocumentEvent e){filter();}public void changedUpdate(DocumentEvent e){filter();}});
        severity.addActionListener(e -> filter());
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) showSelectedFinding();
        });
    }

    private void investigateTarget(String target) {
        severity.setSelectedItem(ALL_SEVERITIES);
        rule.setSelectedItem(ALL_RULES);
        scoredOnly.setSelected(false);
        search.setText(target);
        filter();
        views.setSelectedIndex(0);
    }

    int smokeShowScoredAlerts() {
        if (!scoredOnly.isSelected()) scoredOnly.doClick();
        return table.getRowCount();
    }

    private void showSelectedFinding() {
        int selected = table.getSelectedRow();
        if (selected < 0) {
            detail.setText("");
            return;
        }
        int row = table.convertRowIndexToModel(selected);
        String detectionRule = (String) model.getValueAt(row, 1);
        detail.setText(model.getValueAt(row, 0) + " · " + detectionRule + "\n"
                + model.getValueAt(row, 3) + riskExplanation((Integer) model.getValueAt(row, 2))
                + patternExplanation(detectionRule));
        detail.setCaretPosition(0);
    }

    private static String patternExplanation(String detectionRule) {
        return switch (detectionRule) {
            case "PASSWORD_SPRAY" -> "\nPattern: one source attempted multiple accounts within the configured window.";
            case "DISTRIBUTED_BRUTE_FORCE" -> "\nPattern: multiple source IPs failed to sign in to the same account.";
            case "SUCCESS_AFTER_FAILURES" -> "\nPattern: a successful login followed repeated failures for the same source and account.";
            case "UNUSUAL_LOGIN_TIME" -> "\nPattern: a successful login occurred outside the configured login hours.";
            default -> "";
        };
    }
    void update(ReportSnapshot snapshot) {
        summaries.update(snapshot);
        model.setRowCount(0);
        Set<String> levels = new LinkedHashSet<>(List.of("CRITICAL", "HIGH", "MEDIUM", "LOW"));
        Set<String> rules = new TreeSet<>();
        for (var alert : snapshot.alerts()) {
            var score = alert.riskScore();
            model.addRow(new Object[]{alert.severity(), alert.rule(),
                    score.isPresent() ? score.getAsInt() : null, alert.details()});
            levels.add(alert.severity());
            rules.add(alert.rule());
        }
        updateChoices(severity, ALL_SEVERITIES, levels);
        updateChoices(rule, ALL_RULES, rules);
        detail.setText("");
        filter();
    }

    private static void updateChoices(JComboBox<String> selector, String all, Set<String> values) {
        var choices = new DefaultComboBoxModel<String>();
        choices.addElement(all);
        values.forEach(choices::addElement);
        selector.setModel(choices);
    }
    private static String riskExplanation(Integer score) {
        if (score == null) return "";
        return "\nRisk score: " + score + "/100 (" + AlertSeverity.forRiskScore(score) + ")";
    }
    @SuppressWarnings("unchecked")
    private void filter() {
        if (!(table.getRowSorter() instanceof TableRowSorter<?>)) return;
        var sorter = (TableRowSorter<DefaultTableModel>) table.getRowSorter();
        String query = search.getText().strip().toLowerCase(Locale.ROOT);
        Object level = severity.getSelectedItem();
        Object selectedRule = rule.getSelectedItem();
        boolean requireScore = scoredOnly.isSelected();
        sorter.setRowFilter(new RowFilter<DefaultTableModel, Integer>() {
            @Override public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> entry) {
                if (requireScore && entry.getValue(2) == null) return false;
                if (level != null && !ALL_SEVERITIES.equals(level) && !level.equals(entry.getStringValue(0))) return false;
                if (selectedRule != null && !ALL_RULES.equals(selectedRule)
                        && !selectedRule.equals(entry.getStringValue(1))) return false;
                for (int column = 0; column < model.getColumnCount(); column++) {
                    if (entry.getStringValue(column).toLowerCase(Locale.ROOT).contains(query)) return true;
                }
                return false;
            }
        });
        count.setText(table.getRowCount() + " of " + model.getRowCount() + " alerts");
    }
}
