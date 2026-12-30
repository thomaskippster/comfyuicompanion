package de.tki.comfyuicompanion.ui.video;

import de.tki.comfyuicompanion.ui.ThemeManager;
import de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette;

import javax.swing.*;
import java.awt.*;

/**
 * Handles UI theming and button state management for VideoArchitectTab.
 */
public final class VideoArchitectThemeHandler {

    private VideoArchitectThemeHandler() {}

    public static void applyTheme(JComponent root,
                                  boolean darkMode,
                                  JLabel videoPresetLabel,
                                  JLabel videoPreviewLabel,
                                  JList<?> timelineListView,
                                  JScrollPane timelineScroll,
                                  JTextArea videoConsoleArea,
                                  JTextArea storyboardJsonArea,
                                  JButton btnSuggestSubject,
                                  JButton btnAutoPilot,
                                  JButton btnGenerateScenes,
                                  JButton btnMasterRender) {
        if (videoPresetLabel != null) {
            Color c = UIManager.getColor("PromptLab.presetForeground");
            if (c != null) videoPresetLabel.setForeground(c);
        }
        if (videoPreviewLabel != null) {
            videoPreviewLabel.setBackground(UIManager.getColor("TextField.background"));
        }
        Color surface = ThemeManager.getCardBackgroundColor();
        if (timelineListView != null) {
            timelineListView.setBackground(surface);
        }
        if (timelineScroll != null && timelineScroll.getViewport() != null) {
            timelineScroll.getViewport().setBackground(surface);
        }
        if (videoConsoleArea != null) {
            videoConsoleArea.setBackground(UIManager.getColor("TextArea.background"));
            videoConsoleArea.setForeground(UIManager.getColor("TextArea.foreground"));
        }
        if (storyboardJsonArea != null) {
            storyboardJsonArea.setBackground(UIManager.getColor("TextArea.background"));
            storyboardJsonArea.setForeground(UIManager.getColor("TextArea.foreground"));
        }
        if (btnSuggestSubject != null) {
            btnSuggestSubject.putClientProperty("Button.background", ThemeManager.getAccentColor());
            btnSuggestSubject.putClientProperty("Button.foreground", Color.WHITE);
        }
        if (btnAutoPilot != null) {
            btnAutoPilot.putClientProperty("Button.background", CreativeStudioPalette.STATUS_WARNING);
            btnAutoPilot.putClientProperty("Button.foreground", Color.BLACK);
        }
        if (btnGenerateScenes != null) {
            btnGenerateScenes.putClientProperty("Button.background", ThemeManager.getAccentColor());
            btnGenerateScenes.putClientProperty("Button.foreground", Color.WHITE);
        }
        if (btnMasterRender != null) {
            btnMasterRender.putClientProperty("Button.background", CreativeStudioPalette.STATUS_WARNING);
            btnMasterRender.putClientProperty("Button.foreground", Color.BLACK);
        }
        root.revalidate();
        root.repaint();
    }

    public static void setButtonsDisabled(boolean disabled, JButton... buttons) {
        SwingUtilities.invokeLater(() -> {
            for (JButton btn : buttons) {
                if (btn != null) {
                    btn.setEnabled(!disabled);
                }
            }
        });
    }
}
