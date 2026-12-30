package de.tki.comfyuicompanion.ui.theme;

/**
 * Spacing, type, radii, and hit targets for the Creative Studio design system.
 * Spacing follows a 4 px grid. Radii stay large enough that cards and buttons
 * read as rounded, and the hit target meets WCAG 2.2 target size.
 */
public final class DesignTokens {

    public static final int SPACE_1 = 4;
    public static final int SPACE_2 = 8;
    public static final int SPACE_3 = 12;
    public static final int SPACE_4 = 16;
    public static final int SPACE_5 = 24;
    public static final int SPACE_6 = 32;
    public static final int SPACE_7 = 48;

    public static final int RADIUS_CONTROL = 10;
    public static final int RADIUS_BUTTON = 12;
    public static final int RADIUS_CARD = 16;
    public static final int RADIUS_PILL = 999;

    public static final int FOCUS_WIDTH = 2;
    public static final int HIT_TARGET = 36;
    public static final int TAB_HEIGHT = 44;
    public static final int TABLE_ROW = 36;

    public static final float TYPE_CAPTION = 12f;
    public static final float TYPE_BODY = 14f;
    public static final float TYPE_TITLE = 18f;
    public static final float TYPE_DISPLAY = 28f;

    /**
     * Single source of truth for the UI font family. Prefers Segoe UI, then
     * Inter, then the platform SansSerif, so every direct font call matches
     * the {@code UIManager} default installed by {@code ThemeManager}.
     */
    private static String cachedFamily;

    public static String fontFamily() {
        if (cachedFamily == null) {
            String family = "SansSerif";
            try {
                for (String name : java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                        .getAvailableFontFamilyNames()) {
                    if (name.equalsIgnoreCase("Segoe UI")) {
                        family = "Segoe UI";
                        break;
                    }
                    if (name.equalsIgnoreCase("Inter") && family.equals("SansSerif")) {
                        family = "Inter";
                    }
                }
            } catch (Exception ignored) {
            }
            cachedFamily = family;
        }
        return cachedFamily;
    }

    /** Logical UI font used by callers that do not go through {@code UIManager}. */
    public static java.awt.Font font(int style, float size) {
        return new java.awt.Font(fontFamily(), style, Math.round(size));
    }

    public static java.awt.Font plain(float size) {
        return font(java.awt.Font.PLAIN, size);
    }

    public static java.awt.Font bold(float size) {
        return font(java.awt.Font.BOLD, size);
    }

    public static java.awt.Font caption() {
        return plain(TYPE_CAPTION);
    }

    public static java.awt.Font body() {
        return plain(TYPE_BODY);
    }

    public static java.awt.Font title() {
        return bold(TYPE_TITLE);
    }

    public static java.awt.Font display() {
        return bold(TYPE_DISPLAY);
    }

    private DesignTokens() {
    }
}
