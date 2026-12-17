package de.tki.comfyuicompanion.ui;

import de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette;
import org.junit.jupiter.api.Test;

import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
            assertEquals(18, UIManager.getInt("Component.arc"));
            assertEquals("CreativeStudioLight", UIManager.getLookAndFeel().getName());

            ThemeManager.applyTheme(true);
            assertEquals(CreativeStudioPalette.DARK_BG, ThemeManager.getAppBackgroundColor());
            assertEquals(CreativeStudioPalette.DARK_CARD, ThemeManager.getCardBackgroundColor());
            assertEquals(CreativeStudioPalette.DARK_TEXT, ThemeManager.getTextColor());
            assertEquals(CreativeStudioPalette.ACCENT_PURPLE, ThemeManager.getAccentColor());
            assertEquals(18, UIManager.getInt("Button.arc"));
            assertEquals("CreativeStudioDark", UIManager.getLookAndFeel().getName());
        });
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
