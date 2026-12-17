package de.tki.comfyuicompanion.ui.theme;

import org.junit.jupiter.api.Test;

import java.awt.Color;

import static org.junit.jupiter.api.Assertions.assertTrue;

class DesignSystemTest {

    private static final double AA_TEXT = 4.5;

    @Test
    void bothThemesClearWcagAaForTextAndButtons() {
        assertPair(CreativeStudioPalette.DARK_TEXT, CreativeStudioPalette.DARK_BG);
        assertPair(CreativeStudioPalette.DARK_TEXT_SECONDARY, CreativeStudioPalette.DARK_BG);
        assertPair(CreativeStudioPalette.DARK_TEXT, CreativeStudioPalette.DARK_CARD);
        assertPair(CreativeStudioPalette.DARK_TEXT_SECONDARY, CreativeStudioPalette.DARK_CARD);
        assertPair(CreativeStudioPalette.ACCENT_LINK_DARK, CreativeStudioPalette.DARK_BG);
        assertPair(CreativeStudioPalette.DARK_TEAL, CreativeStudioPalette.DARK_BG);
        assertPair(Color.WHITE, CreativeStudioPalette.ACCENT_BUTTON);

        assertPair(CreativeStudioPalette.LIGHT_TEXT, CreativeStudioPalette.LIGHT_BG);
        assertPair(CreativeStudioPalette.LIGHT_TEXT_SECONDARY, CreativeStudioPalette.LIGHT_BG);
        assertPair(CreativeStudioPalette.LIGHT_TEXT, CreativeStudioPalette.LIGHT_CARD);
        assertPair(CreativeStudioPalette.LIGHT_TEXT_SECONDARY, CreativeStudioPalette.LIGHT_CARD);
        assertPair(CreativeStudioPalette.ACCENT_LINK_LIGHT, CreativeStudioPalette.LIGHT_BG);
        assertPair(CreativeStudioPalette.LIGHT_TEAL, CreativeStudioPalette.LIGHT_BG);
        assertPair(CreativeStudioPalette.ACCENT_BUTTON, Color.WHITE);
    }

    @Test
    void spacingAndRadiiStayOnTheDesignGrid() {
        assertTrue(DesignTokens.SPACE_2 == DesignTokens.SPACE_1 * 2);
        assertTrue(DesignTokens.RADIUS_BUTTON >= DesignTokens.RADIUS_CONTROL);
        assertTrue(DesignTokens.RADIUS_CARD > DesignTokens.RADIUS_CONTROL);
        assertTrue(DesignTokens.HIT_TARGET >= 24);
        assertTrue(DesignTokens.FOCUS_WIDTH >= 2);
        assertTrue(DesignTokens.TYPE_BODY >= DesignTokens.TYPE_CAPTION);
    }

    private static void assertPair(Color foreground, Color background) {
        double ratio = CreativeStudioPalette.contrastRatio(foreground, background);
        assertTrue(ratio >= AA_TEXT, () -> ratio + " is below WCAG AA for " + foreground + " on " + background);
    }
}
