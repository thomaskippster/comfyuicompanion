package de.tki.comfyuicompanion.util;

import org.junit.jupiter.api.Test;

import javax.swing.ImageIcon;
import java.io.File;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VideoThumbnailExtractorTest {

    @Test
    void missingFileReturnsNull() {
        assertNull(VideoThumbnailExtractor.extractThumbnail(new File("missing-clip.mp4"), 120, 120, 1000));
    }

    @Test
    void extractsPreviewFromComfyOutputClip() {
        File clip = new File("C:/AI/comfyuidata/output/video/Wan2.2_image_to_video_00001_.mp4");
        if (!clip.isFile()) {
            clip = new File("C:/AI/comfyuidata/output/video/videoarchitect_1_base_00004_.mp4");
        }
        if (!clip.isFile()) {
            return;
        }

        ImageIcon icon = VideoThumbnailExtractor.extractThumbnail(clip, 120, 120, 1000);
        assertNotNull(icon, "gallery preview should decode a frame from " + clip.getName());
        assertEquals(120, icon.getIconWidth());
        assertEquals(120, icon.getIconHeight());
        assertTrue(icon.getImage() != null);
    }
}
