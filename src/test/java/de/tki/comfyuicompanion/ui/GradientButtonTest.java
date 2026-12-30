package de.tki.comfyuicompanion.ui;

import de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette;
import de.tki.comfyuicompanion.ui.theme.DesignTokens;
import org.junit.jupiter.api.Test;

import javax.swing.Icon;
import javax.swing.JButton;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GradientButtonTest {

    @Test
    void disabledDashboardFillStaysTheSamePurple() {
        Color accent = CreativeStudioPalette.ACCENT_BUTTON;
        Color filled = GradientButton.fillFor(false, false, false, true);
        assertEquals(accent.getRed(), filled.getRed());
        assertEquals(accent.getGreen(), filled.getGreen());
        assertEquals(accent.getBlue(), filled.getBlue());
        assertEquals(255, filled.getAlpha());

        Color faded = GradientButton.fillFor(false, false, false, false);
        assertEquals(150, faded.getAlpha());
    }

    @Test
    void compactButtonsSharePaddingAndKeepTheirIconWhenDisabled() {
        Icon icon = new Icon() {
            @Override public void paintIcon(Component c, Graphics g, int x, int y) { }
            @Override public int getIconWidth() { return 14; }
            @Override public int getIconHeight() { return 14; }
        };
        GradientButton launch = GradientButton.compact("Launch", icon);
        GradientButton restart = GradientButton.compact("Restart", icon);
        restart.setEnabled(false);
        assertEquals(launch.getBorder().getBorderInsets(launch), restart.getBorder().getBorderInsets(restart));
        assertTrue(launch.getMinimumSize().height >= DesignTokens.HIT_TARGET);
        assertEquals(launch.getMinimumSize().height, restart.getMinimumSize().height);
        assertSame(icon, restart.getDisabledIcon());
        assertEquals(Color.WHITE, restart.getForeground());
        assertEquals(GradientButton.baseColor(GradientButton.Variant.PRIMARY, true),
                GradientButton.baseColor(GradientButton.Variant.PRIMARY, false));
        assertTrue(GradientButton.baseColor(GradientButton.Variant.SECONDARY, true).getRGB()
                != CreativeStudioPalette.ACCENT_BUTTON.getRGB());
    }
}
