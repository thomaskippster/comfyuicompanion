package de.tki.comfyuicompanion.ui.video;

import de.tki.comfyuicompanion.ui.ThemeManager;
import de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette;
import java.awt.Component;
import java.awt.Container;
import javax.swing.JLabel;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * The Video Architect fine-tune dialog reuses a VideoSamplingParamsPanel
 * built once at panel-construction time. Its label colors must be
 * re-applied from the current theme when the dialog opens, otherwise a
 * dark/light switch leaves near-white labels on a light background
 * (or vice versa).
 */
class VideoSamplingParamsPanelThemeTest {

    private static JLabel firstLabel(Container root) {
        for (Component child : root.getComponents()) {
            if (child instanceof JLabel) {
                return (JLabel) child;
            }
            if (child instanceof Container) {
                JLabel found = firstLabel((Container) child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    @Test
    void refreshThemeFollowsCurrentTheme() {
        VideoSamplingParamsPanel panel = new VideoSamplingParamsPanel(null);
        JLabel label = firstLabel(panel);
        assertNotNull(label, "panel must contain at least one label");

        ThemeManager.applyTheme(true);
        panel.refreshTheme();
        assertEquals(CreativeStudioPalette.DARK_TEXT, label.getForeground());

        ThemeManager.applyTheme(false);
        panel.refreshTheme();
        assertEquals(CreativeStudioPalette.LIGHT_TEXT, label.getForeground());
    }
}
