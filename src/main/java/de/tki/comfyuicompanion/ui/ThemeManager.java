package de.tki.comfyuicompanion.ui;

import de.tki.comfyuicompanion.ui.theme.CreativeStudioDarkLaf;
import de.tki.comfyuicompanion.ui.theme.CreativeStudioLightLaf;
import de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette;
import de.tki.comfyuicompanion.ui.theme.DesignTokens;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import javax.swing.plaf.ColorUIResource;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class ThemeManager {

    private static final Logger logger = LoggerFactory.getLogger(ThemeManager.class);
    
    private static boolean isDarkMode = true;
    private static final List<Runnable> observers = new ArrayList<>();

    public static final Color APP_BG_COLOR = CreativeStudioPalette.DARK_BG;
    public static final Color CARD_BG_COLOR = CreativeStudioPalette.DARK_CARD;
    public static final Color TEXT_PRIMARY = CreativeStudioPalette.DARK_TEXT;
    public static final Color TEXT_SECONDARY = CreativeStudioPalette.DARK_TEXT_SECONDARY;
    public static final Color BORDER_COLOR = CreativeStudioPalette.DARK_BORDER;
    public static final Color ACCENT_COLOR_PRIMARY = CreativeStudioPalette.ACCENT_PURPLE;

    public static final Color LIGHT_BG = CreativeStudioPalette.LIGHT_BG;
    public static final Color LIGHT_CARD_BG = CreativeStudioPalette.LIGHT_CARD;
    public static final Color LIGHT_TEXT = CreativeStudioPalette.LIGHT_TEXT;
    public static final Color LIGHT_TEXT_SEC = CreativeStudioPalette.LIGHT_TEXT_SECONDARY;
    public static final Color LIGHT_BORDER = CreativeStudioPalette.LIGHT_BORDER;
    public static final Color LIGHT_ACCENT = CreativeStudioPalette.ACCENT_PURPLE;

    public static boolean isDarkMode() {
        return isDarkMode;
    }

    public static void setDarkMode(boolean dark) {
        isDarkMode = dark;
    }

    public static void toggleTheme() {
        isDarkMode = !isDarkMode;
        applyTheme(isDarkMode);
        notifyObservers();
    }

    private static volatile Font cachedDefaultFont = null;

    private static Font getOrDetectDefaultFont() {
        if (cachedDefaultFont == null) {
            cachedDefaultFont = new Font(DesignTokens.fontFamily(), Font.PLAIN, (int) DesignTokens.TYPE_BODY);
        }
        return cachedDefaultFont;
    }

    /** Mode-aware font in the detected UI family; same family as the UIManager default. */
    public static Font font(int style, float size) {
        return new Font(DesignTokens.fontFamily(), style, Math.round(size));
    }

    /**
     * Applies the Creative Studio look and feel and installs palette overrides
     * so a runtime switch does not leave dark colors on the light theme.
     */
    public static void applyTheme(boolean darkMode) {
        try {
            setDarkMode(darkMode);
            UIManager.put("defaultFont", getOrDetectDefaultFont());
            if (darkMode) {
                UIManager.setLookAndFeel(new CreativeStudioDarkLaf());
            } else {
                UIManager.setLookAndFeel(new CreativeStudioLightLaf());
            }
            installPalette(darkMode);
        } catch (Exception e) {
            logger.error("Failed to apply LookAndFeel theme: {}", e.getMessage(), e);
        }
    }

    /**
     * Writes every custom UI default for the active palette. User defaults survive
     * {@code setLookAndFeel}, so both modes must overwrite the same keys.
     */
    private static void installPalette(boolean dark) {
        installComponentFonts();
        Color bg = ui(CreativeStudioPalette.background(dark));
        Color card = ui(CreativeStudioPalette.card(dark));
        Color border = ui(CreativeStudioPalette.border(dark));
        Color text = ui(CreativeStudioPalette.text(dark));
        Color secondary = ui(CreativeStudioPalette.textSecondary(dark));
        Color teal = ui(CreativeStudioPalette.teal(dark));
        Color input = ui(CreativeStudioPalette.input(dark));
        Color hover = ui(CreativeStudioPalette.hover(dark));
        Color accent = ui(CreativeStudioPalette.ACCENT_BUTTON);
        Color onAccent = ui(Color.WHITE);
        Color link = ui(CreativeStudioPalette.accentLink(dark));

        UIManager.put("Button.arc", DesignTokens.RADIUS_BUTTON);
        UIManager.put("Component.arc", DesignTokens.RADIUS_BUTTON);
        UIManager.put("TextComponent.arc", DesignTokens.RADIUS_CONTROL);
        UIManager.put("ProgressBar.arc", DesignTokens.RADIUS_PILL);
        UIManager.put("CheckBox.arc", 8);
        UIManager.put("Component.focusWidth", DesignTokens.FOCUS_WIDTH);
        UIManager.put("Component.innerFocusWidth", 1);
        UIManager.put("Component.focusColor", accent);
        UIManager.put("TitlePane.unifiedBackground", true);
        UIManager.put("CheckBox.icon.focusWidth", DesignTokens.FOCUS_WIDTH);
        UIManager.put("PasswordField.showRevealButton", true);
        UIManager.put("Button.margin", new Insets(8, 16, 8, 16));
        UIManager.put("TextComponent.margin", new Insets(6, 10, 6, 10));
        UIManager.put("TabbedPane.tabHeight", DesignTokens.TAB_HEIGHT);
        UIManager.put("TabbedPane.tabInsets", new Insets(8, 16, 8, 16));
        UIManager.put("Table.rowHeight", DesignTokens.TABLE_ROW);
        UIManager.put("ScrollBar.width", 12);
        UIManager.put("ScrollBar.thumbArc", DesignTokens.RADIUS_PILL);
        UIManager.put("ScrollBar.showButtons", false);

        UIManager.put("DefaultBackgroundColor", bg);
        UIManager.put("Panel.background", bg);
        UIManager.put("Label.foreground", text);
        UIManager.put("Label.disabledForeground", secondary);

        UIManager.put("Table.background", card);
        UIManager.put("Table.foreground", text);
        UIManager.put("Table.selectionBackground", accent);
        UIManager.put("Table.selectionForeground", onAccent);
        UIManager.put("Table.rowHeight", DesignTokens.TABLE_ROW);
        UIManager.put("List.background", card);
        UIManager.put("List.foreground", text);
        UIManager.put("List.selectionBackground", accent);
        UIManager.put("List.selectionForeground", onAccent);

        UIManager.put("TextArea.background", input);
        UIManager.put("TextArea.foreground", text);
        UIManager.put("TextField.background", input);
        UIManager.put("TextField.foreground", text);
        UIManager.put("PasswordField.background", input);
        UIManager.put("PasswordField.foreground", text);
        UIManager.put("ComboBox.background", input);
        UIManager.put("ComboBox.foreground", text);
        UIManager.put("Spinner.background", input);
        UIManager.put("Spinner.foreground", text);

        UIManager.put("Component.borderColor", border);
        UIManager.put("Component.focusedBorderColor", accent);
        UIManager.put("TextComponent.borderWidth", 1);
        UIManager.put("Separator.foreground", border);

        Color buttonBg = ui(dark ? CreativeStudioPalette.DARK_HOVER : CreativeStudioPalette.LIGHT_CARD);
        Color buttonHover = ui(CreativeStudioPalette.buttonHover(dark));
        Color buttonPress = ui(CreativeStudioPalette.buttonPress(dark));
        UIManager.put("Button.background", buttonBg);
        UIManager.put("Button.foreground", text);
        UIManager.put("Button.focusedBackground", buttonHover);
        UIManager.put("Button.hoverBackground", buttonHover);
        UIManager.put("Button.hoverForeground", text);
        UIManager.put("Button.pressedBackground", buttonPress);
        UIManager.put("Button.default.background", accent);
        UIManager.put("Button.default.foreground", onAccent);
        UIManager.put("Button.default.hoverBackground", ui(CreativeStudioPalette.ACCENT_BUTTON.brighter()));
        UIManager.put("Button.default.focusedBackground", ui(CreativeStudioPalette.ACCENT_BUTTON.brighter()));
        UIManager.put("Button.toolbar.hoverBackground", buttonHover);
        UIManager.put("Button.borderColor", border);
        UIManager.put("Button.borderWidth", 1);
        UIManager.put("Button.arc", DesignTokens.RADIUS_BUTTON);
        UIManager.put("Button.disabledBackground", buttonBg);
        UIManager.put("Button.disabledText", secondary);
        UIManager.put("Button.disabledBorderColor", border);
        UIManager.put("ButtonUI", RoleButtonUI.class.getName());

        UIManager.put("ScrollBar.track", bg);
        UIManager.put("ScrollBar.thumb", border);

        UIManager.put("TabbedPane.background", bg);
        UIManager.put("TabbedPane.foreground", secondary);
        UIManager.put("TabbedPane.selectedBackground", card);
        UIManager.put("TabbedPane.selectedForeground", text);
        UIManager.put("TabbedPane.underlineColor", accent);
        UIManager.put("TabbedPane.underlineHeight", 3);
        UIManager.put("TabbedPane.focusColor", accent);
        UIManager.put("TabbedPane.tabHeight", DesignTokens.TAB_HEIGHT);
        UIManager.put("TabbedPane.contentAreaColor", bg);

        UIManager.put("ProgressBar.foreground", teal);
        UIManager.put("ProgressBar.background", hover);

        UIManager.put("TitlePane.background", bg);
        UIManager.put("TitlePane.foreground", text);

        UIManager.put("Card.background", card);
        UIManager.put("Card.border", border);
        UIManager.put("Card.placeholder", ui(new Color(bg.getRed(), bg.getGreen(), bg.getBlue(), 200)));
        UIManager.put("Card.placeholderBorder", border);
        UIManager.put("Toolbar.customBg", card);
        UIManager.put("SlimStat.titleForeground", text);
        UIManager.put("SlimStat.valueForeground", teal);
        UIManager.put("SlimStat.barForeground", teal);
        UIManager.put("SlimStat.barBackground", ui(dark ? CreativeStudioPalette.DARK_HOVER : CreativeStudioPalette.LIGHT_BORDER));
        UIManager.put("MainTabs.gradientStart", bg);
        UIManager.put("MainTabs.gradientEnd", bg);
        UIManager.put("MainTabs.glowStart", ui(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), dark ? 28 : 18)));
        UIManager.put("PromptLab.presetForeground", link);
        UIManager.put("CreativeStudio.textSecondary", secondary);
        UIManager.put("CreativeStudio.accent", accent);
        UIManager.put("CreativeStudio.link", link);
        UIManager.put("Button.default.background", accent);
        UIManager.put("Button.default.foreground", onAccent);
        UIManager.put("Button.default.hoverBackground", ui(accent.brighter()));
        UIManager.put("CheckBox.icon.selectedBackground", accent);
        UIManager.put("CheckBox.icon.selectedBorderColor", accent);
    }

    /**
     * Installs one font set for every Swing component type. Called from
     * {@link #installPalette(boolean)} for both dark and light themes, so
     * geometry and typography never depend on the active mode; only colors
     * are palette-specific. Components that set an explicit font still win.
     */
    private static void installComponentFonts() {
        Font base = getOrDetectDefaultFont();
        String family = base.getFamily();
        Font body = new Font(family, Font.PLAIN, (int) DesignTokens.TYPE_BODY);
        Font bold = new Font(family, Font.BOLD, (int) DesignTokens.TYPE_BODY);
        Font caption = new Font(family, Font.PLAIN, (int) DesignTokens.TYPE_CAPTION);
        Font title = new Font(family, Font.BOLD, (int) DesignTokens.TYPE_TITLE);

        UIManager.put("Button.font", bold);
        UIManager.put("Label.font", body);
        UIManager.put("TextField.font", body);
        UIManager.put("TextArea.font", body);
        UIManager.put("PasswordField.font", body);
        UIManager.put("ComboBox.font", body);
        UIManager.put("List.font", body);
        UIManager.put("Table.font", body);
        UIManager.put("TableHeader.font", bold);
        UIManager.put("CheckBox.font", body);
        UIManager.put("RadioButton.font", body);
        UIManager.put("TabbedPane.font", body);
        UIManager.put("Menu.font", body);
        UIManager.put("MenuItem.font", body);
        UIManager.put("ToolTip.font", caption);
        UIManager.put("TitlePane.font", title);
        UIManager.put("ScrollPane.font", body);
        UIManager.put("OptionPane.font", body);
        UIManager.put("OptionPane.messageFont", body);
        UIManager.put("ColorChooser.font", body);
        UIManager.put("FileChooser.font", body);
    }

    public static Color getAppBackgroundColor() {
        return CreativeStudioPalette.background(isDarkMode);
    }

    public static Color getCardBackgroundColor() {
        return CreativeStudioPalette.card(isDarkMode);
    }

    public static Color getTextColor() {
        return CreativeStudioPalette.text(isDarkMode);
    }

    public static Color getTextSecondaryColor() {
        return CreativeStudioPalette.textSecondary(isDarkMode);
    }

    public static Color getBorderColor() {
        return CreativeStudioPalette.border(isDarkMode);
    }

    public static Color getAccentColor() {
        return CreativeStudioPalette.ACCENT_PURPLE;
    }

    public static Color getInputBackgroundColor() {
        return CreativeStudioPalette.input(isDarkMode);
    }

    public static Color getHoverColor() {
        return CreativeStudioPalette.hover(isDarkMode);
    }

    public static Color getButtonHoverColor() {
        return CreativeStudioPalette.buttonHover(isDarkMode);
    }

    public static Color getButtonPressColor() {
        return CreativeStudioPalette.buttonPress(isDarkMode);
    }

    public static Color getWarningBackgroundColor() {
        return CreativeStudioPalette.warningBackground(isDarkMode);
    }

    public static Color getWarningForegroundColor() {
        return CreativeStudioPalette.warningForeground(isDarkMode);
    }

    public static Color getStatusOkColor() {
        return CreativeStudioPalette.STATUS_OK;
    }

    public static Color getStatusWarningColor() {
        return CreativeStudioPalette.STATUS_WARNING;
    }

    public static Color getStatusErrorColor() {
        return CreativeStudioPalette.STATUS_ERROR;
    }

    public static void registerObserver(Runnable observer) {
        observers.add(observer);
    }

    private static void notifyObservers() {
        for (Runnable obs : observers) {
            SwingUtilities.invokeLater(obs);
        }
    }

    private static Color ui(Color color) {
        return new ColorUIResource(color);
    }
}
