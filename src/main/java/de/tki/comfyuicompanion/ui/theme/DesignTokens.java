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

    public static final int RADIUS_CONTROL = 16;
    public static final int RADIUS_BUTTON = 20;
    public static final int RADIUS_CARD = 22;
    public static final int RADIUS_PILL = 999;

    public static final int FOCUS_WIDTH = 2;
    public static final int HIT_TARGET = 36;
    public static final int TAB_HEIGHT = 44;
    public static final int TABLE_ROW = 36;

    public static final float TYPE_CAPTION = 12f;
    public static final float TYPE_BODY = 14f;
    public static final float TYPE_TITLE = 18f;
    public static final float TYPE_DISPLAY = 28f;

    private DesignTokens() {
    }
}
