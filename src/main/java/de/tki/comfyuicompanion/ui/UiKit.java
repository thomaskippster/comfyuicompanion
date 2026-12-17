package de.tki.comfyuicompanion.ui;

import de.tki.comfyuicompanion.ui.theme.DesignTokens;

import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.ScrollPaneConstants;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Insets;

/**
 * Shared styling helpers so tabs, dialogs, and toolbars pick up the same
 * radii, type scale, and hit targets instead of one-off fonts.
 */
public final class UiKit {

    private UiKit() {
    }

    public static void styleHeading(JLabel label, String styleClass) {
        label.putClientProperty("FlatLaf.styleClass", styleClass);
        label.setFont(label.getFont().deriveFont(Font.BOLD, DesignTokens.TYPE_TITLE));
    }

    public static void styleCaption(JLabel label) {
        Font font = label.getFont();
        label.setFont(font.deriveFont(Font.PLAIN, DesignTokens.TYPE_CAPTION));
        label.setForeground(ThemeManager.getTextSecondaryColor());
    }

    /**
     * Walks a built window and lifts undersized text, buttons, and missing
     * accessible descriptions up to the design system.
     */
    /**
     * Wraps a prompt so the scrollbar sits beside the glyphs and the viewport
     * ends on a whole line instead of slicing the last row.
     */
    public static JScrollPane wrapWrappingText(JTextArea area, int visibleRows) {
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setMargin(new Insets(6, 8, 6, 18));
        JScrollPane scroll = new JScrollPane(area);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(area.getFontMetrics(area.getFont()).getHeight());
        int line = Math.max(1, area.getFontMetrics(area.getFont()).getHeight());
        Insets margin = area.getMargin();
        int height = visibleRows * line + margin.top + margin.bottom + 2;
        scroll.setPreferredSize(new Dimension(120, height));
        scroll.setMinimumSize(new Dimension(80, height));
        scroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
        scroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        return scroll;
    }

    public static void polish(Component root) {
        if (root == null) {
            return;
        }
        if (root instanceof JComponent component) {
            Font font = component.getFont();
            if (font != null && font.getSize() < DesignTokens.TYPE_CAPTION && !(component instanceof JTabbedPane)) {
                component.setFont(font.deriveFont(DesignTokens.TYPE_CAPTION));
            }
        }
        if (root instanceof AbstractButton button) {
            if (button.getText() != null && !button.getText().isBlank()) {
                Dimension min = button.getMinimumSize();
                int width = Math.max(min.width, DesignTokens.HIT_TARGET);
                int height = Math.max(min.height, DesignTokens.HIT_TARGET);
                button.setMinimumSize(new Dimension(width, height));
            }
            button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            String tip = button.getToolTipText();
            if (tip != null && button.getAccessibleContext().getAccessibleDescription() == null) {
                button.getAccessibleContext().setAccessibleDescription(tip);
            }
        }
        if (root instanceof JLabel label) {
            String tip = label.getToolTipText();
            if (tip != null && label.getAccessibleContext().getAccessibleDescription() == null) {
                label.getAccessibleContext().setAccessibleDescription(tip);
            }
        }
        if (root instanceof Container container && !(root instanceof JTabbedPane)) {
            for (Component child : container.getComponents()) {
                polish(child);
            }
        } else if (root instanceof JTabbedPane tabs) {
            for (Component child : tabs.getComponents()) {
                polish(child);
            }
        }
    }
}
