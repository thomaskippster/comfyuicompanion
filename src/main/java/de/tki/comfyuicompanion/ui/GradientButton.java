package de.tki.comfyuicompanion.ui;

import de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Primary action button painted with a purple-to-teal horizontal gradient.
 */
public class GradientButton extends JButton {

    public GradientButton(String text) {
        this(text, null);
    }

    public GradientButton(String text, Icon icon) {
        super(text, icon);
        setContentAreaFilled(false);
        setOpaque(false);
        setFocusPainted(false);
        setForeground(Color.WHITE);
        setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setRolloverEnabled(true);
    }

    @Override
    public void updateUI() {
        super.updateUI();
        setContentAreaFilled(false);
        setOpaque(false);
        setFocusPainted(false);
        setForeground(Color.WHITE);
        setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int arc = CreativeStudioPalette.ARC;
        boolean dark = ThemeManager.isDarkMode();
        Color start = CreativeStudioPalette.ACCENT_PURPLE;
        Color end = CreativeStudioPalette.teal(dark);
        if (!isEnabled()) {
            start = new Color(start.getRed(), start.getGreen(), start.getBlue(), 140);
            end = new Color(end.getRed(), end.getGreen(), end.getBlue(), 140);
        } else if (getModel().isPressed()) {
            start = start.darker();
            end = end.darker();
        } else if (getModel().isRollover()) {
            start = start.brighter();
            end = end.brighter();
        }
        g2.setPaint(new GradientPaint(0, 0, start, getWidth(), 0, end));
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
        g2.dispose();
        super.paintComponent(g);
    }
}
