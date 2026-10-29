package org.filadh.fiji.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

public final class LogPanel
extends JPanel {
    private static final int MAX_CHARS = 200000;
    private final JTextArea area = new JTextArea();

    public LogPanel() {
        super(new BorderLayout());
        this.setBorder(BorderFactory.createTitledBorder("Log"));
        this.area.setEditable(false);
        this.area.setLineWrap(true);
        this.area.setWrapStyleWord(true);
        this.area.setFont(new Font("Monospaced", 0, 16));
        this.add((Component)new JScrollPane(this.area), "Center");
    }

    public void appendLine(String string) {
        Runnable runnable = () -> {
            this.area.append((string == null ? "" : string) + System.lineSeparator());
            int n = this.area.getDocument().getLength();
            if (n > 200000) {
                this.area.replaceRange("...log truncated..." + System.lineSeparator(), 0, n - 200000);
            }
            this.area.setCaretPosition(this.area.getDocument().getLength());
        };
        if (SwingUtilities.isEventDispatchThread()) {
            runnable.run();
        } else {
            SwingUtilities.invokeLater(runnable);
        }
    }

    public void clear() {
        if (SwingUtilities.isEventDispatchThread()) {
            this.area.setText("");
        } else {
            SwingUtilities.invokeLater(() -> this.area.setText(""));
        }
    }
}

