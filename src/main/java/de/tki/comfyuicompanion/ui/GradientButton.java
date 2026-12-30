package de.tki.comfyuicompanion.ui;

import de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette;
import de.tki.comfyuicompanion.ui.theme.DesignTokens;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * One button family for the whole app. The shape never changes.
 * Primary is the single purple action, secondary is the quiet companion,
 * danger is the same shape in red.
 */
public class GradientButton extends JButton {

    public enum Variant {
        PRIMARY,
        SECONDARY,
        DANGER
    }

    private final boolean compact;
    private final Variant variant;
    /** When set, a disabled button keeps a solid fill instead of the faded one. */
    private boolean fullColorWhenDisabled;

    public GradientButton(String text) {
        this(text, null, false, Variant.PRIMARY);
    }

    public GradientButton(String text, Icon icon) {
        this(text, icon, false, Variant.PRIMARY);
    }

    public static GradientButton of(String text, Icon icon, Variant variant) {
        return new GradientButton(text, icon, false, variant);
    }

    public static GradientButton compact(String text, Icon icon) {
        return compact(text, icon, Variant.PRIMARY);
    }

    public static GradientButton compact(String text, Icon icon, Variant variant) {
        return new GradientButton(text, icon, true, variant);
    }

    private GradientButton(String text, Icon icon, boolean compact, Variant variant) {
        super(text, icon);
        this.compact = compact;
        this.variant = variant == null ? Variant.PRIMARY : variant;
        if (icon != null) {
            setDisabledIcon(icon);
        }
        applyChrome();
        getAccessibleContext().setAccessibleName(text);
    }

    public Variant getVariant() {
        return variant;
    }

    /** Keeps a disabled button the same solid fill instead of a faded one. */
    public void setFullColorWhenDisabled(boolean fullColorWhenDisabled) {
        this.fullColorWhenDisabled = fullColorWhenDisabled;
        repaint();
    }

    @Override
    public Color getForeground() {
        return labelColor(variant, ThemeManager.isDarkMode());
    }

    @Override
    public void updateUI() {
        super.updateUI();
        applyChrome();
        if (getIcon() != null) {
            setDisabledIcon(getIcon());
        }
    }

    private void applyChrome() {
        setContentAreaFilled(false);
        setOpaque(false);
        setFocusPainted(false);
        setForeground(labelColor(variant, ThemeManager.isDarkMode()));
        int padY = compact ? 6 : 8;
        int padX = compact ? 12 : 16;
        setBorder(BorderFactory.createEmptyBorder(padY, padX, padY, padX));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setRolloverEnabled(true);
        setMinimumSize(new java.awt.Dimension(DesignTokens.HIT_TARGET, DesignTokens.HIT_TARGET));
    }

    static Color fillFor(boolean enabled, boolean pressed, boolean rollover) {
        return fillFor(Variant.PRIMARY, enabled, pressed, rollover, false, true);
    }

    static Color fillFor(boolean enabled, boolean pressed, boolean rollover, boolean fullColorWhenDisabled) {
        return fillFor(Variant.PRIMARY, enabled, pressed, rollover, fullColorWhenDisabled, true);
    }

    static Color fillFor(Variant variant, boolean enabled, boolean pressed, boolean rollover,
                          boolean fullColorWhenDisabled, boolean dark) {
        Color base = baseColor(variant, dark);
        if (!enabled && !fullColorWhenDisabled) {
            return new Color(base.getRed(), base.getGreen(), base.getBlue(), 150);
        }
        if (enabled && pressed) {
            return base.darker();
        }
        if (enabled && rollover) {
            return base.brighter();
        }
        return base;
    }

    static Color baseColor(Variant variant, boolean dark) {
        return switch (variant) {
            case SECONDARY -> dark ? CreativeStudioPalette.DARK_HOVER : CreativeStudioPalette.LIGHT_CARD;
            case DANGER -> CreativeStudioPalette.DANGER;
            case PRIMARY -> CreativeStudioPalette.ACCENT_BUTTON;
        };
    }

    static Color labelColor(Variant variant, boolean dark) {
        if (variant == Variant.SECONDARY && !dark) {
            return CreativeStudioPalette.LIGHT_TEXT;
        }
        return Color.WHITE;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int arc = DesignTokens.RADIUS_BUTTON;
        boolean dark = ThemeManager.isDarkMode();
        g2.setColor(fillFor(variant, isEnabled(), getModel().isPressed(), getModel().isRollover(),
                fullColorWhenDisabled, dark));
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
        if (variant == Variant.SECONDARY) {
            g2.setColor(dark ? CreativeStudioPalette.DARK_BORDER : CreativeStudioPalette.LIGHT_BORDER);
            g2.drawRoundRect(0, 0, Math.max(0, getWidth() - 1), Math.max(0, getHeight() - 1), arc, arc);
        }
        if (isFocusOwner()) {
            g2.setColor(variant == Variant.PRIMARY ? Color.WHITE : CreativeStudioPalette.ACCENT_BUTTON);
            g2.setStroke(new java.awt.BasicStroke(2f));
            g2.drawRoundRect(3, 3, Math.max(0, getWidth() - 7), Math.max(0, getHeight() - 7), arc, arc);
        }
        g2.dispose();
        super.paintComponent(g);
    }
}
