package de.tki.comfyuicompanion.ui;

import de.tki.comfyuicompanion.ui.theme.CreativeStudioDarkLaf;
import de.tki.comfyuicompanion.ui.theme.CreativeStudioLightLaf;
import de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette;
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
            Font defaultFont = new Font("Segoe UI", Font.PLAIN, 13);
            try {
                for (String fontName : GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()) {
                    if (fontName.equalsIgnoreCase("Inter") || fontName.equalsIgnoreCase("Roboto")) {
                        defaultFont = new Font(fontName, Font.PLAIN, 13);
                        break;
                    }
                }
            } catch (Exception ignored) {
            }
            cachedDefaultFont = defaultFont;
        }
        return cachedDefaultFont;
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
        Color bg = ui(CreativeStudioPalette.background(dark));
        Color card = ui(CreativeStudioPalette.card(dark));
        Color border = ui(CreativeStudioPalette.border(dark));
        Color text = ui(CreativeStudioPalette.text(dark));
        Color secondary = ui(CreativeStudioPalette.textSecondary(dark));
        Color teal = ui(CreativeStudioPalette.teal(dark));
        Color input = ui(CreativeStudioPalette.input(dark));
        Color hover = ui(CreativeStudioPalette.hover(dark));
        Color purple = ui(CreativeStudioPalette.ACCENT_PURPLE);
        Color onAccent = ui(Color.WHITE);

        UIManager.put("Button.arc", CreativeStudioPalette.ARC);
        UIManager.put("Component.arc", CreativeStudioPalette.ARC);
        UIManager.put("TextComponent.arc", CreativeStudioPalette.ARC);
        UIManager.put("ProgressBar.arc", 999);
        UIManager.put("CheckBox.arc", 8);
        UIManager.put("TitlePane.unifiedBackground", true);
        UIManager.put("CheckBox.icon.focusWidth", 1);
        UIManager.put("PasswordField.showRevealButton", true);

        UIManager.put("DefaultBackgroundColor", bg);
        UIManager.put("Panel.background", bg);
        UIManager.put("Label.foreground", text);
        UIManager.put("Label.disabledForeground", secondary);

        UIManager.put("Table.background", card);
        UIManager.put("Table.foreground", text);
        UIManager.put("Table.selectionBackground", purple);
        UIManager.put("Table.selectionForeground", onAccent);
        UIManager.put("List.background", card);
        UIManager.put("List.foreground", text);
        UIManager.put("List.selectionBackground", purple);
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
        UIManager.put("Component.focusedBorderColor", purple);
        UIManager.put("TextComponent.borderWidth", 1);
        UIManager.put("Separator.foreground", border);

        UIManager.put("Button.background", card);
        UIManager.put("Button.foreground", text);
        UIManager.put("Button.focusedBackground", hover);
        UIManager.put("Button.hoverBackground", hover);
        UIManager.put("Button.hoverForeground", text);
        UIManager.put("Button.pressedBackground", border);
        UIManager.put("Button.borderColor", border);
        UIManager.put("Button.borderWidth", 1);
        UIManager.put("Button.disabledText", secondary);

        UIManager.put("ScrollBar.track", bg);
        UIManager.put("ScrollBar.thumb", border);

        UIManager.put("TabbedPane.background", bg);
        UIManager.put("TabbedPane.foreground", secondary);
        UIManager.put("TabbedPane.selectedBackground", card);
        UIManager.put("TabbedPane.selectedForeground", text);
        UIManager.put("TabbedPane.underlineColor", purple);
        UIManager.put("TabbedPane.underlineHeight", 3);
        UIManager.put("TabbedPane.focusColor", purple);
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
        UIManager.put("MainTabs.glowStart", ui(new Color(purple.getRed(), purple.getGreen(), purple.getBlue(), dark ? 22 : 16)));
        UIManager.put("PromptLab.presetForeground", purple);
        UIManager.put("CreativeStudio.textSecondary", secondary);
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
