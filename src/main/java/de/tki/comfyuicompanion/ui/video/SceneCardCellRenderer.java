package de.tki.comfyuicompanion.ui.video;

import de.tki.comfyuicompanion.domain.Scene;
import de.tki.comfyuicompanion.ui.ThemeManager;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import java.awt.FlowLayout;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.ListCellRenderer;
import javax.swing.border.EmptyBorder;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.io.File;
import de.tki.comfyuicompanion.ui.UiKit;
import de.tki.comfyuicompanion.ui.theme.CreativeStudioPalette;

/**
 * Custom ListCellRenderer that renders timeline scenes as styled cards with
 * badges, status flags, and narration previews.
 */
public class SceneCardCellRenderer extends JPanel implements ListCellRenderer<Scene> {
    private final JLabel titleLabel = new JLabel();
    private final JLabel statusBadge = new JLabel();
    private final JLabel filterBadge = new JLabel();
    private final JLabel detailsLabel = new JLabel();
    private final JLabel promptLabel = new JLabel();
    private final JLabel narrationLabel = new JLabel();
    private final JLabel pathLabel = new JLabel();
    private int listWidthHint = 640;

    public SceneCardCellRenderer() {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(new EmptyBorder(8, 12, 8, 12));
        setOpaque(true);

        titleLabel.setFont(UiKit.font(Font.BOLD, 13));
        statusBadge.setFont(UiKit.font(Font.BOLD, 10));
        statusBadge.setOpaque(true);

        filterBadge.setFont(UiKit.font(Font.BOLD, 10));
        filterBadge.setOpaque(true);

        detailsLabel.setFont(UiKit.font(Font.PLAIN, 11));
        detailsLabel.setForeground(ThemeManager.getTextSecondaryColor());

        promptLabel.setFont(UiKit.font(Font.PLAIN, 12));
        narrationLabel.setFont(UiKit.font(Font.ITALIC, 11));
        narrationLabel.setForeground(ThemeManager.getTextSecondaryColor());

        pathLabel.setFont(new Font("Monospaced", Font.PLAIN, 10));
        pathLabel.setForeground(ThemeManager.getTextSecondaryColor());

        JPanel topRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        topRow.setOpaque(false);
        topRow.add(titleLabel);
        topRow.add(statusBadge);
        topRow.add(filterBadge);
        topRow.add(detailsLabel);

        add(topRow);
        add(Box.createVerticalStrut(4));
        add(promptLabel);
        add(Box.createVerticalStrut(2));
        add(narrationLabel);
        add(Box.createVerticalStrut(3));
        add(pathLabel);
    }

    @Override
    public Component getListCellRendererComponent(JList<? extends Scene> list, Scene scene, int index, boolean isSelected, boolean cellHasFocus) {
        if (scene == null) return this;

        int viewportWidth = list != null ? list.getWidth() : 0;
        if (viewportWidth <= 0 && list != null && list.getParent() != null) {
            viewportWidth = list.getParent().getWidth();
        }
        listWidthHint = Math.max(320, viewportWidth > 0 ? viewportWidth : 640);

        titleLabel.setText("Scene: " + scene.getSceneId());
        titleLabel.setForeground(ThemeManager.getAccentColor());

        int durSecs = Math.max(1, (scene.getEndFrame() - scene.getStartFrame()) / 24);
        detailsLabel.setText(String.format("(%ds, %d frames | CFG: %.1f | Steps: %d)",
                durSecs, (scene.getEndFrame() - scene.getStartFrame()), scene.getCfgScale(), scene.getSteps()));

        boolean hasVideo = scene.getVideoPath() != null && new File(scene.getVideoPath()).exists();
        boolean hasAudio = scene.getAudioPath() != null && new File(scene.getAudioPath()).exists();

        if (hasVideo && hasAudio) {
            statusBadge.setText(" 🎬 Video & Audio Ready ");
            statusBadge.setBackground(CreativeStudioPalette.withAlpha(CreativeStudioPalette.BADGE_EMERALD, 45));
            statusBadge.setForeground(CreativeStudioPalette.BADGE_EMERALD);
            statusBadge.setBorder(BorderFactory.createLineBorder(CreativeStudioPalette.withAlpha(CreativeStudioPalette.BADGE_EMERALD, 100), 1, true));
        } else if (hasVideo) {
            statusBadge.setText(" 🎬 Video Ready ");
            statusBadge.setBackground(CreativeStudioPalette.withAlpha(CreativeStudioPalette.BADGE_EMERALD, 45));
            statusBadge.setForeground(CreativeStudioPalette.BADGE_EMERALD);
            statusBadge.setBorder(BorderFactory.createLineBorder(CreativeStudioPalette.withAlpha(CreativeStudioPalette.BADGE_EMERALD, 100), 1, true));
        } else if (hasAudio) {
            statusBadge.setText(" 🎙️ Audio Ready ");
            statusBadge.setBackground(CreativeStudioPalette.withAlpha(CreativeStudioPalette.DOWNLOADING_BLUE, 45));
            statusBadge.setForeground(CreativeStudioPalette.DOWNLOADING_BLUE);
            statusBadge.setBorder(BorderFactory.createLineBorder(CreativeStudioPalette.withAlpha(CreativeStudioPalette.DOWNLOADING_BLUE, 100), 1, true));
        } else {
            statusBadge.setText(" ⏳ Pending ");
            statusBadge.setBackground(CreativeStudioPalette.withAlpha(CreativeStudioPalette.BADGE_MUTED, 45));
            statusBadge.setForeground(ThemeManager.getTextSecondaryColor());
            statusBadge.setBorder(BorderFactory.createLineBorder(CreativeStudioPalette.withAlpha(CreativeStudioPalette.BADGE_MUTED, 100), 1, true));
        }

        if (Math.abs(scene.getContrast() - 1.0) > 0.01 || Math.abs(scene.getBrightness()) > 0.01) {
            filterBadge.setVisible(true);
            filterBadge.setText(String.format(java.util.Locale.US, " 🎨 OpenCV: %.2fx, %+d ", scene.getContrast(), (int) scene.getBrightness()));
            filterBadge.setBackground(CreativeStudioPalette.withAlpha(CreativeStudioPalette.ACCENT_PURPLE, 45));
            filterBadge.setForeground(CreativeStudioPalette.ACCENT_PURPLE);
            filterBadge.setBorder(BorderFactory.createLineBorder(CreativeStudioPalette.withAlpha(CreativeStudioPalette.ACCENT_PURPLE, 100), 1, true));
        } else {
            filterBadge.setVisible(false);
        }

        int wrapWidth = Math.max(240, listWidthHint - 48);
        promptLabel.setText(htmlWrap("Visual: " + (scene.getPrompt() != null ? scene.getPrompt() : ""), wrapWidth));
        promptLabel.setForeground(isSelected ? list.getSelectionForeground() : ThemeManager.getTextColor());

        String narration = scene.getNarrationText();
        if (narration != null && !narration.trim().isEmpty()) {
            narrationLabel.setText(htmlWrap("Narration: \"" + narration + "\"", wrapWidth));
            narrationLabel.setVisible(true);
        } else {
            narrationLabel.setVisible(false);
        }

        String kfInfo = (scene.getSpeakerImagePath() != null && !scene.getSpeakerImagePath().trim().isEmpty())
                ? " | Keyframe: " + new File(scene.getSpeakerImagePath()).getName() : "";
        String audioInfo = hasAudio ? " | Audio: " + new File(scene.getAudioPath()).getName() : "";
        String fileLabel = hasVideo ? new File(scene.getVideoPath()).getName() : "Not generated";
        pathLabel.setText(htmlWrap("File: " + fileLabel + kfInfo + audioInfo, wrapWidth));

        if (isSelected) {
            setBackground(list.getSelectionBackground());
        } else {
            setBackground(index % 2 == 0 ? ThemeManager.getCardBackgroundColor()
                    : ThemeManager.getCardBackgroundColor());
        }

        return this;
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension preferred = super.getPreferredSize();
        if (listWidthHint > 0) {
            preferred.width = Math.min(preferred.width, listWidthHint);
        }
        return preferred;
    }

    static String htmlWrap(String text, int widthPx) {
        return "<html><body style='width:" + Math.max(160, widthPx) + "px'>" + escapeHtml(text) + "</body></html>";
    }

    static String escapeHtml(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
