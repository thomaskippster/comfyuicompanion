package de.tki.comfyuicompanion.ui;

import de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette;
import de.tki.comfyuicompanion.ui.theme.DesignTokens;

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
 * Primary action painted as a pill. The fill stays dark enough for white text.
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
        setBorder(BorderFactory.createEmptyBorder(8, 18, 8, 18));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setRolloverEnabled(true);
        setMinimumSize(new java.awt.Dimension(DesignTokens.HIT_TARGET, DesignTokens.HIT_TARGET));
        getAccessibleContext().setAccessibleName(text);
    }

    @Override
    public void updateUI() {
        super.updateUI();
        setContentAreaFilled(false);
        setOpaque(false);
        setFocusPainted(false);
        setForeground(Color.WHITE);
        setBorder(BorderFactory.createEmptyBorder(8, 18, 8, 18));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int arc = DesignTokens.RADIUS_PILL;
        Color start = CreativeStudioPalette.ACCENT_BUTTON;
        Color end = new Color(0x7C3AED);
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
        if (isFocusOwner()) {
            g2.setColor(Color.WHITE);
            g2.setStroke(new java.awt.BasicStroke(2f));
            g2.drawRoundRect(3, 3, Math.max(0, getWidth() - 7), Math.max(0, getHeight() - 7), arc, arc);
        }
        g2.dispose();
        super.paintComponent(g);
    }
}
