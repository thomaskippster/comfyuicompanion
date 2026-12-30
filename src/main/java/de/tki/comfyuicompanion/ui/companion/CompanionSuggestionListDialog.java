package de.tki.comfyuicompanion.ui.companion;

import de.tki.comfyuicompanion.service.companion.RankedHint;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;
import java.util.function.Consumer;

/**
 * Ranked suggestion list. The first row is the one Pixel is already saying.
 */
public class CompanionSuggestionListDialog extends JDialog {

    public CompanionSuggestionListDialog(Frame owner, List<RankedHint> hints,
                                         Consumer<RankedHint> onOpen, Consumer<RankedHint> onDismiss) {
        super(owner, "Alle Vorschläge", false);
        JPanel list = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1;
        gbc.weighty = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(6, 8, 6, 8);
        gbc.anchor = GridBagConstraints.NORTHWEST;
        if (hints == null || hints.isEmpty()) {
            list.add(new JLabel("Gerade habe ich keinen Vorschlag."), gbc);
            gbc.gridy++;
            gbc.weighty = 1;
            gbc.fill = GridBagConstraints.BOTH;
            list.add(new JPanel(), gbc);
        } else {
            int shown = Math.min(hints.size(), 12);
            for (int i = 0; i < shown; i++) {
                RankedHint hint = hints.get(i);
                JPanel row = new JPanel(new BorderLayout(8, 4));
                row.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
                JLabel text = new JLabel("<html><b>" + (i + 1) + ". " + escape(hint.hint().title())
                        + "</b> · " + escape(hint.category())
                        + "<br>" + escape(hint.hint().message()) + "</html>");
                row.add(text, BorderLayout.CENTER);
                JPanel actions = new JPanel();
                if (hint.hint().actionLabel() != null && !hint.hint().actionLabel().isBlank()) {
                    JButton open = new JButton(hint.hint().actionLabel());
                    open.addActionListener(e -> {
                        if (onOpen != null) {
                            onOpen.accept(hint);
                        }
                    });
                    actions.add(open);
                }
                JButton later = new JButton("Später");
                later.addActionListener(e -> {
                    if (onDismiss != null) {
                        onDismiss.accept(hint);
                    }
                    row.setVisible(false);
                });
                actions.add(later);
                row.add(actions, BorderLayout.EAST);
                list.add(row, gbc);
                gbc.gridy++;
            }
            gbc.weighty = 1;
            gbc.fill = GridBagConstraints.BOTH;
            list.add(new JPanel(), gbc);
        }
        JScrollPane scroll = new JScrollPane(list);
        scroll.setPreferredSize(new Dimension(640, 420));
        setContentPane(scroll);
        pack();
        setLocationRelativeTo(owner);
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
