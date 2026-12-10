package com.dsla.desktop.ui;

import com.dsla.desktop.backend.DesktopTlsProfile;

import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.nio.file.Path;

/** Select and validate a coordinator profile without copying secret material. */
final class SecuritySettingsPanel extends JPanel {
    private final JTextField[] paths = {Theme.text(""), Theme.text(""), Theme.text(""), Theme.text("")};
    private final JButton validate = Theme.button("Validate TLS files", true);
    private final JCheckBox requireTls = new JCheckBox("Require authenticated TLS for external workers");
    private final JLabel feedback = Theme.label("Select the coordinator PKCS#12 files and password files.", 13, false, Theme.MUTED);
    private DesktopTlsProfile profile;
    private long revision;

    SecuritySettingsPanel(Path root) {
        super(new BorderLayout(0, 12));
        setOpaque(false);
        var fields = Theme.panel(new GridLayout(4, 1, 0, 4));
        String[] names = {"Coordinator identity store", "Identity password file", "Trusted worker store", "Trust password file"};
        for (int index = 0; index < paths.length; index++) {
            var path = paths[index];
            path.setColumns(24);
            var label = Theme.label(names[index], 13, true, Theme.TEXT);
            label.setLabelFor(path);
            var browse = Theme.button("Browse", false);
            browse.addActionListener(event -> {
                var picker = new JFileChooser(root.toFile());
                if (picker.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                    path.setText(picker.getSelectedFile().getAbsolutePath());
                }
            });
            path.getDocument().addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent event) { invalidateProfile(); }
                @Override public void removeUpdate(DocumentEvent event) { invalidateProfile(); }
                @Override public void changedUpdate(DocumentEvent event) { invalidateProfile(); }
            });
            fields.add(Theme.flow(label, path, browse));
        }
        add(fields, BorderLayout.NORTH);
        add(Theme.flow(requireTls, validate, feedback), BorderLayout.CENTER);
        validate.addActionListener(event -> validateFiles(root));
    }

    private void invalidateProfile() {
        revision++;
        profile = null;
        feedback.setText("Validate the current TLS files before connecting.");
    }

    private void validateFiles(Path root) {
        DesktopTlsProfile candidate;
        try {
            candidate = new DesktopTlsProfile(path(root, 0), path(root, 1), path(root, 2), path(root, 3));
        } catch (IllegalArgumentException invalid) {
            feedback.setText("Select four valid TLS file paths.");
            return;
        }
        long ticket = revision;
        validate.setEnabled(false);
        feedback.setText("Validating TLS stores.");
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception {
                candidate.validate();
                return null;
            }
            @Override protected void done() {
                validate.setEnabled(true);
                if (ticket != revision) return;
                try {
                    get();
                    profile = candidate;
                    feedback.setText("TLS files validated for this desktop session.");
                } catch (Exception invalid) {
                    profile = null;
                    feedback.setText("TLS files could not be loaded. Check store contents and password files.");
                }
            }
        }.execute();
    }

    private Path path(Path root, int index) {
        String value = paths[index].getText().strip();
        if (value.isEmpty()) throw new IllegalArgumentException("TLS file is missing");
        return root.resolve(value).normalize();
    }

    DesktopTlsProfile profile() { return profile; }
    boolean tlsRequired() { return requireTls.isSelected(); }
}
