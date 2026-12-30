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
    /** Raised button surface on hover (dark). */
    public static final Color DARK_BUTTON_HOVER = new Color(0x2A3148);
    /** Raised button surface on press (dark). */
    public static final Color DARK_BUTTON_PRESS = DARK_CARD;

    public static final Color LIGHT_BG = new Color(0xF6F3FF);
    public static final Color LIGHT_CARD = new Color(0xFFFFFF);
    public static final Color LIGHT_BORDER = new Color(0xE4DCF7);
    public static final Color LIGHT_TEXT = new Color(0x1A1430);
    public static final Color LIGHT_TEXT_SECONDARY = new Color(0x5B5678);
    public static final Color LIGHT_TEAL = new Color(0x0F766E);
    public static final Color LIGHT_INPUT = new Color(0xFFFFFF);
    public static final Color LIGHT_HOVER = new Color(0xF3EEFF);
    /** Raised button surface on hover (light). */
    public static final Color LIGHT_BUTTON_HOVER = LIGHT_HOVER;
    /** Raised button surface on press (light). */
    public static final Color LIGHT_BUTTON_PRESS = LIGHT_BORDER;

    public static final Color WARNING_BORDER = new Color(0xF59E0B);
    /** Destructive actions. Same button shape as the accent, different color. */
    public static final Color DANGER = new Color(0xB91C1C);

    /** Mode-independent status colors (dots, tray icons, status text). */
    public static final Color STATUS_OK = new Color(0x22C55E);
    public static final Color STATUS_WARNING = new Color(255, 204, 0);
    public static final Color STATUS_ERROR = new Color(220, 50, 50);

    public static final Color WARNING_DARK_BG = new Color(0x3A2A12);
    public static final Color WARNING_DARK_FG = new Color(0xFBBF24);
    public static final Color WARNING_LIGHT_BG = new Color(0xFFF7ED);
    public static final Color WARNING_LIGHT_FG = new Color(0xB45309);

    /** Shared card/badge status colors (same in dark and light). */
    public static final Color READY_GREEN = new Color(34, 197, 130);
    public static final Color PARTIAL_AMBER = new Color(255, 153, 0);
    public static final Color DOWNLOADING_BLUE = new Color(59, 130, 246);
    public static final Color BADGE_EMERALD = new Color(16, 185, 129);
    public static final Color BADGE_INDIGO = new Color(79, 70, 229);
    public static final Color BADGE_AMBER = new Color(217, 119, 6);
    public static final Color BADGE_MUTED = new Color(112, 138, 144);

    /** Mode-independent red text (tables, badges). */
    public static final Color ERROR_RED = new Color(239, 68, 68);
    /** Teal success text (\"installed\" states). */
    public static final Color SUCCESS_TEAL = new Color(0, 180, 160);

    /** Table status foregrounds, light/dark variants. */
    public static final Color STATUS_OK_LIGHT = new Color(16, 149, 106);
    public static final Color STATUS_OK_DARK = SUCCESS_TEAL;
    public static final Color STATUS_WARN_LIGHT = new Color(194, 65, 12);
    public static final Color STATUS_WARN_DARK = new Color(224, 169, 109);
    public static final Color STATUS_RED_LIGHT = new Color(220, 38, 38);
    public static final Color STATUS_RED_DARK = new Color(226, 88, 88);
    public static final Color STATUS_INFO_LIGHT = new Color(2, 132, 199);
    public static final Color STATUS_INFO_DARK = new Color(0, 150, 186);

    /** Alert banner (license panel). */
    public static final Color ALERT_DARK_BG = new Color(45, 30, 15);
    public static final Color ALERT_LIGHT_BG = new Color(254, 243, 199);
    public static final Color ALERT_DARK_BORDER = new Color(146, 64, 14);
    /** NSFW highlight box. */
    public static final Color NSFW_DARK_BG = new Color(60, 20, 20);
    public static final Color NSFW_LIGHT_BG = new Color(254, 226, 226);

    /** Workflow status pills (Ready / Missing). */
    public static final Color PILL_READY_BG = new Color(20, 83, 45);
    public static final Color PILL_READY_FG = new Color(74, 222, 128);
    public static final Color PILL_MISSING_BG = new Color(120, 53, 15);
    public static final Color PILL_MISSING_FG = new Color(251, 191, 36);

    public static Color statusOk(boolean dark) {
        return dark ? STATUS_OK_DARK : STATUS_OK_LIGHT;
    }

    public static Color statusWarn(boolean dark) {
        return dark ? STATUS_WARN_DARK : STATUS_WARN_LIGHT;
    }

    public static Color statusRed(boolean dark) {
        return dark ? STATUS_RED_DARK : STATUS_RED_LIGHT;
    }

    public static Color statusInfo(boolean dark) {
        return dark ? STATUS_INFO_DARK : STATUS_INFO_LIGHT;
    }

    public static Color alertBackground(boolean dark) {
        return dark ? ALERT_DARK_BG : ALERT_LIGHT_BG;
    }

    public static Color alertBorder(boolean dark) {
        return dark ? ALERT_DARK_BORDER : WARNING_BORDER;
    }

    public static Color nsfwBackground(boolean dark) {
        return dark ? NSFW_DARK_BG : NSFW_LIGHT_BG;
    }

    /** Same RGB as {@code base}, with the given 0–255 alpha. */
    public static Color withAlpha(Color base, int alpha) {
        return new Color(base.getRed(), base.getGreen(), base.getBlue(), alpha);
    }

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
        return dark ? WARNING_DARK_BG : WARNING_LIGHT_BG;
    }

    public static Color warningForeground(boolean dark) {
        return dark ? WARNING_DARK_FG : WARNING_LIGHT_FG;
    }

    public static Color buttonHover(boolean dark) {
        return dark ? DARK_BUTTON_HOVER : LIGHT_BUTTON_HOVER;
    }

    public static Color buttonPress(boolean dark) {
        return dark ? DARK_BUTTON_PRESS : LIGHT_BUTTON_PRESS;
    }
}
