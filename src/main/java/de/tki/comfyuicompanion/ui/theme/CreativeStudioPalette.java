package de.tki.comfyuicompanion.ui.theme;

import java.awt.Color;

/**
 * Central Creative Studio palette for dark and light mode.
 * FlatLaf theme classes and custom-painted components both read these values.
 */
public final class CreativeStudioPalette {

    public static final int ARC = DesignTokens.RADIUS_BUTTON;

    public static final Color ACCENT_PURPLE = new Color(0xA855F7);
    /** Button and selection fill. White text on this purple clears WCAG AA. */
    public static final Color ACCENT_BUTTON = new Color(0x6D28D9);
    public static final Color ACCENT_LINK_DARK = new Color(0xC4B5FD);
    public static final Color ACCENT_LINK_LIGHT = new Color(0x6D28D9);

    public static final Color DARK_BG = new Color(0x0B0D14);
    public static final Color DARK_CARD = new Color(0x141726);
    public static final Color DARK_BORDER = new Color(0x24283A);
    public static final Color DARK_TEXT = new Color(0xF4F1FF);
    public static final Color DARK_TEXT_SECONDARY = new Color(0x9AA3C0);
    public static final Color DARK_TEAL = new Color(0x14B8A6);
    public static final Color DARK_INPUT = new Color(0x0E1018);
    public static final Color DARK_HOVER = new Color(0x1C2136);

    public static final Color LIGHT_BG = new Color(0xF6F3FF);
    public static final Color LIGHT_CARD = new Color(0xFFFFFF);
    public static final Color LIGHT_BORDER = new Color(0xE4DCF7);
    public static final Color LIGHT_TEXT = new Color(0x1A1430);
    public static final Color LIGHT_TEXT_SECONDARY = new Color(0x5B5678);
    public static final Color LIGHT_TEAL = new Color(0x0F766E);
    public static final Color LIGHT_INPUT = new Color(0xFFFFFF);
    public static final Color LIGHT_HOVER = new Color(0xF3EEFF);

    public static final Color WARNING_BORDER = new Color(0xF59E0B);

    private CreativeStudioPalette() {
    }

    public static Color background(boolean dark) {
        return dark ? DARK_BG : LIGHT_BG;
    }

    public static Color card(boolean dark) {
        return dark ? DARK_CARD : LIGHT_CARD;
    }

    public static Color border(boolean dark) {
        return dark ? DARK_BORDER : LIGHT_BORDER;
    }

    public static Color text(boolean dark) {
        return dark ? DARK_TEXT : LIGHT_TEXT;
    }

    public static Color textSecondary(boolean dark) {
        return dark ? DARK_TEXT_SECONDARY : LIGHT_TEXT_SECONDARY;
    }

    public static Color teal(boolean dark) {
        return dark ? DARK_TEAL : LIGHT_TEAL;
    }

    public static Color accentLink(boolean dark) {
        return dark ? ACCENT_LINK_DARK : ACCENT_LINK_LIGHT;
    }

    /**
     * WCAG relative-luminance contrast ratio. 4.5 is AA for normal text.
     */
    public static double contrastRatio(Color a, Color b) {
        double lighter = Math.max(relativeLuminance(a), relativeLuminance(b));
        double darker = Math.min(relativeLuminance(a), relativeLuminance(b));
        return (lighter + 0.05) / (darker + 0.05);
    }

    private static double relativeLuminance(Color color) {
        double r = channel(color.getRed());
        double g = channel(color.getGreen());
        double b = channel(color.getBlue());
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double channel(int value) {
        double s = value / 255.0;
        return s <= 0.04045 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }

    public static Color input(boolean dark) {
        return dark ? DARK_INPUT : LIGHT_INPUT;
    }

    public static Color hover(boolean dark) {
        return dark ? DARK_HOVER : LIGHT_HOVER;
    }

    public static Color warningBackground(boolean dark) {
        return dark ? new Color(0x3A2A12) : new Color(0xFFF7ED);
    }

    public static Color warningForeground(boolean dark) {
        return dark ? new Color(0xFBBF24) : new Color(0xB45309);
    }
}
