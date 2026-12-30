package de.tki.comfyuicompanion.ui;

import de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette;
import java.awt.Color;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The Fine-tune ("Sampling") dialog reuses a block built once at
 * panel-construction time. Its label colors must be re-applied from the
 * current theme when the dialog opens, otherwise a dark/light switch leaves
 * near-white labels on a light background (or vice versa).
 */
class PromptLabParametersPanelThemeTest {

    @Test
    void refreshFollowsCurrentTheme() {
        JPanel block = new JPanel();
        JLabel label = new JLabel("Steps");
        block.add(label);
        block.add(new JSpinner());

        ThemeManager.applyTheme(true);
        PromptLabParametersPanel.refreshSamplerBlockTheme(block);
        assertEquals(CreativeStudioPalette.DARK_TEXT, label.getForeground());

        ThemeManager.applyTheme(false);
        PromptLabParametersPanel.refreshSamplerBlockTheme(block);
        assertEquals(CreativeStudioPalette.LIGHT_TEXT, label.getForeground());
    }

    @Test
    void lightTextIsDarkEnoughForLightBackground() {
        ThemeManager.applyTheme(false);
        Color fg = ThemeManager.getTextColor();
        // LIGHT_TEXT (0x1A1430) must read as dark text, not near-white.
        assertEquals(new Color(0x1A1430), fg);
    }
}
