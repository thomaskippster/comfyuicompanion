package de.tki.comfyuicompanion.ui;

import de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette;
import de.tki.comfyuicompanion.ui.theme.DesignTokens;
import org.junit.jupiter.api.Test;

import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreativeStudioThemeTest {

    @Test
    void switchesBetweenLightAndDarkPalettes() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ThemeManager.applyTheme(false);
            assertEquals(CreativeStudioPalette.LIGHT_BG, ThemeManager.getAppBackgroundColor());
            assertEquals(CreativeStudioPalette.LIGHT_CARD, ThemeManager.getCardBackgroundColor());
            assertEquals(CreativeStudioPalette.LIGHT_TEXT, ThemeManager.getTextColor());
            assertEquals(CreativeStudioPalette.LIGHT_TEXT_SECONDARY, ThemeManager.getTextSecondaryColor());
            assertEquals(CreativeStudioPalette.LIGHT_BORDER, ThemeManager.getBorderColor());
            assertEquals(de.tki.comfyuicompanion.ui.theme.DesignTokens.RADIUS_BUTTON, UIManager.getInt("Component.arc"));
            assertEquals("CreativeStudioLight", UIManager.getLookAndFeel().getName());

            ThemeManager.applyTheme(true);
            assertEquals(CreativeStudioPalette.DARK_BG, ThemeManager.getAppBackgroundColor());
            assertEquals(CreativeStudioPalette.DARK_CARD, ThemeManager.getCardBackgroundColor());
            assertEquals(CreativeStudioPalette.DARK_TEXT, ThemeManager.getTextColor());
            assertEquals(CreativeStudioPalette.ACCENT_PURPLE, ThemeManager.getAccentColor());
            assertEquals(de.tki.comfyuicompanion.ui.theme.DesignTokens.RADIUS_BUTTON, UIManager.getInt("Button.arc"));
            assertEquals("CreativeStudioDark", UIManager.getLookAndFeel().getName());

            javax.swing.JButton save = new javax.swing.JButton("Save");
            save.putClientProperty("JButton.buttonType", "accent");
            assertEquals("primary", save.getClientProperty("FlatLaf.styleClass"));
            javax.swing.JButton plain = new javax.swing.JButton("Refresh");
            assertEquals(null, plain.getClientProperty("FlatLaf.styleClass"));
            javax.swing.JButton delete = new javax.swing.JButton("Delete Selected");
            assertEquals("danger", delete.getClientProperty("FlatLaf.styleClass"));
            assertTrue(String.valueOf(delete.getClientProperty("FlatLaf.style")).contains("#B91C1C"));
        });
    }

    @Test
    void componentFontsAreIdenticalInLightAndDark() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ThemeManager.applyTheme(false);
            java.awt.Font lightBody = (java.awt.Font) UIManager.get("Label.font");
            java.awt.Font lightButton = (java.awt.Font) UIManager.get("Button.font");
            java.awt.Font lightHeader = (java.awt.Font) UIManager.get("TableHeader.font");
            assertEquals((int) de.tki.comfyuicompanion.ui.theme.DesignTokens.TYPE_BODY, lightBody.getSize());
            assertEquals(java.awt.Font.BOLD, lightButton.getStyle());
            assertEquals(java.awt.Font.BOLD, lightHeader.getStyle());

            ThemeManager.applyTheme(true);
            assertEquals(lightBody, (java.awt.Font) UIManager.get("Label.font"));
            assertEquals(lightButton, (java.awt.Font) UIManager.get("Button.font"));
            assertEquals(lightHeader, (java.awt.Font) UIManager.get("TableHeader.font"));
            assertEquals(lightBody, (java.awt.Font) UIManager.get("TextField.font"));
            assertEquals(lightBody, (java.awt.Font) UIManager.get("List.font"));
        });
    }

    @Test
    void centralPaletteAndFontFactoryCoverBothModes() {
        assertNotEquals(CreativeStudioPalette.buttonHover(true), CreativeStudioPalette.buttonHover(false));
        assertNotEquals(CreativeStudioPalette.buttonPress(true), CreativeStudioPalette.buttonPress(false));
        assertNotEquals(CreativeStudioPalette.warningBackground(true), CreativeStudioPalette.warningBackground(false));
        assertNotEquals(CreativeStudioPalette.warningForeground(true), CreativeStudioPalette.warningForeground(false));
        assertEquals(CreativeStudioPalette.STATUS_OK, ThemeManager.getStatusOkColor());
        assertEquals(CreativeStudioPalette.STATUS_WARNING, ThemeManager.getStatusWarningColor());
        assertEquals(CreativeStudioPalette.STATUS_ERROR, ThemeManager.getStatusErrorColor());

        java.awt.Font body = UiKit.bodyFont();
        assertEquals(DesignTokens.fontFamily(), body.getFamily());
        assertEquals(java.awt.Font.PLAIN, body.getStyle());
        assertEquals(DesignTokens.TYPE_BODY, (float) body.getSize());
        assertEquals(java.awt.Font.BOLD, UiKit.boldFont(14).getStyle());
        assertEquals(java.awt.Font.BOLD, UiKit.titleFont().getStyle());
        assertEquals(java.awt.Font.ITALIC, UiKit.font(java.awt.Font.ITALIC, 12).getStyle());
        assertEquals(ThemeManager.font(java.awt.Font.BOLD, 12).getFamily(), UiKit.font(java.awt.Font.BOLD, 12).getFamily());
    }

    @Test
    void themeManagerAccessorsFollowDarkMode() {
        ThemeManager.applyTheme(true);
        assertEquals(CreativeStudioPalette.buttonHover(true), ThemeManager.getButtonHoverColor());
        assertEquals(CreativeStudioPalette.buttonPress(true), ThemeManager.getButtonPressColor());
        assertEquals(CreativeStudioPalette.warningBackground(true), ThemeManager.getWarningBackgroundColor());
        assertEquals(CreativeStudioPalette.input(true), ThemeManager.getInputBackgroundColor());

        ThemeManager.applyTheme(false);
        assertEquals(CreativeStudioPalette.buttonHover(false), ThemeManager.getButtonHoverColor());
        assertEquals(CreativeStudioPalette.buttonPress(false), ThemeManager.getButtonPressColor());
        assertEquals(CreativeStudioPalette.warningBackground(false), ThemeManager.getWarningBackgroundColor());
        assertEquals(CreativeStudioPalette.input(false), ThemeManager.getInputBackgroundColor());
    }

    @Test
    void statusAndAlertHelpersDifferByMode() {
        assertNotEquals(CreativeStudioPalette.statusOk(true), CreativeStudioPalette.statusOk(false));
        assertNotEquals(CreativeStudioPalette.statusWarn(true), CreativeStudioPalette.statusWarn(false));
        assertNotEquals(CreativeStudioPalette.statusRed(true), CreativeStudioPalette.statusRed(false));
        assertNotEquals(CreativeStudioPalette.statusInfo(true), CreativeStudioPalette.statusInfo(false));
        assertNotEquals(CreativeStudioPalette.alertBackground(true), CreativeStudioPalette.alertBackground(false));
        assertNotEquals(CreativeStudioPalette.alertBorder(true), CreativeStudioPalette.alertBorder(false));
        assertNotEquals(CreativeStudioPalette.nsfwBackground(true), CreativeStudioPalette.nsfwBackground(false));
        assertEquals(CreativeStudioPalette.WARNING_BORDER, CreativeStudioPalette.alertBorder(false));
        assertEquals(CreativeStudioPalette.STATUS_OK_DARK, CreativeStudioPalette.statusOk(true));

        java.awt.Color alpha = CreativeStudioPalette.withAlpha(CreativeStudioPalette.BADGE_INDIGO, 210);
        assertEquals(CreativeStudioPalette.BADGE_INDIGO.getRGB() & 0xFFFFFF, alpha.getRGB() & 0xFFFFFF);
        assertEquals(210, alpha.getAlpha());
        assertNotEquals(CreativeStudioPalette.PILL_READY_BG, CreativeStudioPalette.PILL_MISSING_BG);
        assertNotEquals(CreativeStudioPalette.PILL_READY_FG, CreativeStudioPalette.PILL_MISSING_FG);
        assertEquals(CreativeStudioPalette.ERROR_RED, new java.awt.Color(239, 68, 68));
    }

    @Test
    void secretFieldMasksValueAndOffersReveal() {
        JPasswordField field = SecretField.create("token-value");
        assertEquals("token-value", SecretField.value(field));
        assertEquals('\u2022', field.getEchoChar());
        assertEquals(Boolean.TRUE, field.getClientProperty("JPasswordField.showRevealButton"));
        assertTrue(String.valueOf(field.getPassword()).contains("token"));
    }
}
