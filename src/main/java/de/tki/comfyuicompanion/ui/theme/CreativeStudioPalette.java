package de.tki.comfyuicompanion.ui.theme;

import java.awt.Color;

/**
 * Central Creative Studio palette for dark and light mode.
 * FlatLaf theme classes and custom-painted components both read these values.
 */
public final class CreativeStudioPalette {

    public static final int ARC = 18;

    public static final Color ACCENT_PURPLE = new Color(0xA855F7);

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
    public static final Color LIGHT_TEAL = new Color(0x0D9488);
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
