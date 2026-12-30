package de.tki.comfyuicompanion.ui;

import de.tki.comfyuicompanion.ui.theme.DesignTokens;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridBagLayout;
import java.awt.Window;

/**
 * Shared chrome for modal dialogs so light and dark mode share padding, type, and button shape.
 */
public class StandardDialog extends JDialog {

    public StandardDialog(Frame owner, String title) {
        super(owner, title, true);
        applyChrome();
    }

    public StandardDialog(Window owner, String title) {
        super(owner, title, ModalityType.APPLICATION_MODAL);
        applyChrome();
    }

    protected final void applyChrome() {
        setLayout(new BorderLayout());
        Color background = UIManager.getColor("Panel.background");
        if (background != null) {
            getContentPane().setBackground(background);
        }
        getRootPane().putClientProperty("JRootPane.titleBarBackground", background);
    }

    public JPanel createContentPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(
                DesignTokens.SPACE_5, DesignTokens.SPACE_5, DesignTokens.SPACE_5, DesignTokens.SPACE_5));
        return panel;
    }

    public JPanel createHeader(String heading) {
        return createStackedHeader(heading, null);
    }

    /**
     * Title on its own row, actions below so they never paint over the heading.
     */
    public JPanel createStackedHeader(String heading, JComponent actions) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createEmptyBorder(
                DesignTokens.SPACE_5, DesignTokens.SPACE_5, DesignTokens.SPACE_3, DesignTokens.SPACE_5));
        JLabel title = new JLabel(heading);
        title.setFont(DesignTokens.font(Font.BOLD, DesignTokens.TYPE_TITLE));
        Color fg = UIManager.getColor("Label.foreground");
        if (fg != null) {
            title.setForeground(fg);
        }
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(title);
        if (actions != null) {
            panel.add(Box.createVerticalStrut(DesignTokens.SPACE_2));
            actions.setAlignmentX(Component.LEFT_ALIGNMENT);
            actions.setMaximumSize(new Dimension(Integer.MAX_VALUE, actions.getPreferredSize().height + 4));
            panel.add(actions);
        }
        return panel;
    }

    public JPanel createButtonBar(JButton... buttons) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT, DesignTokens.SPACE_2, 0));
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(
                DesignTokens.SPACE_3, DesignTokens.SPACE_5, DesignTokens.SPACE_5, DesignTokens.SPACE_5));
        for (JButton button : buttons) {
            styleDialogButton(button);
            panel.add(button);
        }
        return panel;
    }

    public static void styleDialogButton(JButton button) {
        if (button == null) {
            return;
        }
        button.putClientProperty("JButton.buttonType", "roundRect");
        button.setFont(DesignTokens.font(Font.BOLD, 13));
        Dimension preferred = button.getPreferredSize();
        button.setPreferredSize(new Dimension(Math.max(preferred.width, 88),
                Math.max(DesignTokens.HIT_TARGET, preferred.height)));
    }

    public void finish(int width, int height) {
        setMinimumSize(new Dimension(Math.min(560, width), Math.min(400, height)));
        setSize(width, height);
        setLocationRelativeTo(getOwner());
        setResizable(true);
    }
}
