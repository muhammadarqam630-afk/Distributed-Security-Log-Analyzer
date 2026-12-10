package com.dsla.desktop.ui;

import com.dsla.desktop.backend.DesktopAuditEntry;
import com.dsla.distributed.security.SecurityAudit;

import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.util.LinkedHashSet;
import java.util.Locale;

final class DesktopAuditPanel extends JPanel {
    private static final int LIMIT = 500;
    private final LinkedHashSet<DesktopAuditEntry> entries = new LinkedHashSet<>();
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"UTC time", "Event", "Actor", "Suppressed in prior minute"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTextField search = Theme.text("");
    private final JComboBox<String> type = new JComboBox<>();

    DesktopAuditPanel() {
        super(new BorderLayout(0, 8));
        setOpaque(false);
        var table = new JTable(model);
        Theme.table(table);
        search.setColumns(18);
        search.getAccessibleContext().setAccessibleName("Search audit events");
        type.addItem("All event types");
        for (var event : SecurityAudit.Event.values()) type.addItem(event.name());
        type.addActionListener(event -> render());
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent event) { render(); }
            @Override public void removeUpdate(DocumentEvent event) { render(); }
            @Override public void changedUpdate(DocumentEvent event) { render(); }
        });
        add(Theme.flow(search, type), BorderLayout.NORTH);
        add(Theme.scroll(table), BorderLayout.CENTER);
    }

    void acceptConsole(String consoleTail) {
        boolean added = false;
        for (String line : consoleTail.split("\\R")) {
            var parsed = DesktopAuditEntry.parse(line);
            if (parsed.isPresent() && entries.add(parsed.get())) added = true;
        }
        while (entries.size() > LIMIT) entries.remove(entries.iterator().next());
        if (added) render();
    }

    private void render() {
        model.setRowCount(0);
        String query = search.getText().strip().toLowerCase(Locale.ROOT);
        for (var entry : entries) {
            if (type.getSelectedIndex() > 0 && !entry.event().name().equals(type.getSelectedItem())) continue;
            if (!(entry.event().name() + " " + entry.actor() + " " + entry.time()).toLowerCase(Locale.ROOT).contains(query)) continue;
            model.addRow(new Object[]{entry.time(), entry.event(), entry.actor(), entry.suppressed()});
        }
    }
}
