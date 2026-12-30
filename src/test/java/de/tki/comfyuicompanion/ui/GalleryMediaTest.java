package de.tki.comfyuicompanion.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GalleryMediaTest {

    @TempDir
    Path root;

    @Test
    void recognizesComfyOutputTypes() {
        assertTrue(GalleryMedia.isImage("still.WEBP"));
        assertTrue(GalleryMedia.isImage("frame.gif"));
        assertTrue(GalleryMedia.isVideo("clip.webm"));
        assertTrue(GalleryMedia.isVideo("clip.mov"));
        assertFalse(GalleryMedia.isMedia("notes.txt"));
        assertFalse(GalleryMedia.isImage("clip.mp4"));
    }

    @Test
    void findsNestedMediaAndKeepsNewest() throws IOException {
        Path older = touch(root.resolve("older.png"), 1_000);
        Path nested = touch(root.resolve("video").resolve("take.webm"), 5_000);
        Path newest = touch(root.resolve("day").resolve("batch").resolve("shot.webp"), 9_000);
        touch(root.resolve("ignore.txt"), 20_000);

        List<Path> found = GalleryMedia.newest(root, 2);
        assertEquals(List.of(newest, nested), found);
        assertFalse(found.contains(older));

        List<Path> images = GalleryMedia.newestImages(root, 10);
        assertEquals(List.of(newest, older), images);
    }

    private static Path touch(Path file, long millis) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, "x");
        Files.setLastModifiedTime(file, FileTime.fromMillis(millis));
        return file;
    }
}
