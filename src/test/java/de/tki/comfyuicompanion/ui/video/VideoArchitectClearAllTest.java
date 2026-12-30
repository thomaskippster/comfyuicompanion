package de.tki.comfyuicompanion.ui.video;

import de.tki.comfyuicompanion.domain.Scene;
import org.junit.jupiter.api.Test;

import javax.swing.DefaultListModel;
import javax.swing.JList;
import javax.swing.SwingUtilities;
import java.awt.Dimension;
import java.lang.reflect.InvocationTargetException;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VideoArchitectClearAllTest {

    @Test
    void clearTimelineRemovesScenesAndResetsPreviewAndJson() throws Exception {
        VideoArchitectWorkspacePanel panel = new VideoArchitectWorkspacePanel(
                new VideoArchitectTimelineCoordinator(), null, null);
        DefaultListModel<Scene> model = panel.getTimelineListModel();
        for (int i = 1; i <= 5; i++) {
            Scene scene = new Scene();
            scene.setSceneId(String.valueOf(i));
            scene.setPrompt("Long continuity prompt ".repeat(40) + i);
            scene.setStartFrame(0);
            scene.setEndFrame(96);
            model.addElement(scene);
        }
        panel.getTimelineListView().setSelectedIndex(0);
        panel.updateStoryboardJson();

        SwingUtilities.invokeAndWait(panel::clearTimeline);

        assertTrue(model.isEmpty());
        assertEquals(-1, panel.getTimelineListView().getSelectedIndex());
        assertEquals("[]", panel.getStoryboardJsonArea().getText());
        assertNull(panel.getVideoPreviewLabel().getIcon());
        assertEquals("Select a scene or generate video to preview", panel.getVideoPreviewLabel().getText());
    }

    @Test
    void timelineListTracksViewportWidthAndRendererStaysBounded() throws Exception {
        VideoArchitectWorkspacePanel panel = new VideoArchitectWorkspacePanel(
                new VideoArchitectTimelineCoordinator(), null, null);
        Scene scene = new Scene();
        scene.setSceneId("1");
        scene.setPrompt("Extreme close-up of a highly detailed subject ".repeat(50));
        scene.setNarrationText("A long narration line that would otherwise stretch the card ".repeat(8));
        scene.setVideoPath("C:/AI/comfyuidata/output/video/videoarchitect_1_base_00002_.mp4");
        scene.setStartFrame(0);
        scene.setEndFrame(96);
        panel.getTimelineListModel().addElement(scene);

        JList<Scene> list = panel.getTimelineListView();
        assertTrue(list.getScrollableTracksViewportWidth());

        AtomicReference<Dimension> rendererPref = new AtomicReference<>();
        AtomicReference<Dimension> listPref = new AtomicReference<>();
        assertTimeoutPreemptively(Duration.ofSeconds(3), () -> {
            try {
                SwingUtilities.invokeAndWait(() -> {
                    list.setSize(720, 480);
                    SceneCardCellRenderer renderer = new SceneCardCellRenderer();
                    renderer.getListCellRendererComponent(list, scene, 0, true, false);
                    rendererPref.set(renderer.getPreferredSize());
                    listPref.set(list.getPreferredSize());
                });
            } catch (InterruptedException | InvocationTargetException e) {
                throw new RuntimeException(e);
            }
        });

        assertTrue(rendererPref.get().width <= 720,
                "Renderer width should stay within the list viewport, was " + rendererPref.get().width);
        assertTrue(listPref.get().width <= 800,
                "Timeline list preferred width should stay near the viewport, was " + listPref.get().width);
    }

    @Test
    void htmlWrapEscapesPromptMarkup() {
        String wrapped = SceneCardCellRenderer.htmlWrap("Visual: shot <wide> & \"hero\"", 400);
        assertTrue(wrapped.contains("&lt;wide&gt;"));
        assertTrue(wrapped.contains("&amp;"));
        assertTrue(wrapped.contains("&quot;hero&quot;"));
    }
}
