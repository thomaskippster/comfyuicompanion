package de.tki.comfyuicompanion.ui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Which ComfyUI output files belong in the gallery, and how deep to look.
 * ComfyUI writes stills and clips into the output root and into subfolders.
 */
public final class GalleryMedia {

    /** Root plus nested save folders (for example output/video/clip.mp4). */
    public static final int SCAN_DEPTH = 4;

    private GalleryMedia() {
    }

    public static boolean isVideo(String fileName) {
        String name = lower(fileName);
        return name.endsWith(".mp4") || name.endsWith(".webm")
                || name.endsWith(".mov") || name.endsWith(".mkv");
    }

    public static boolean isImage(String fileName) {
        String name = lower(fileName);
        return name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg")
                || name.endsWith(".webp") || name.endsWith(".gif");
    }

    public static boolean isMedia(String fileName) {
        return isImage(fileName) || isVideo(fileName);
    }

    /**
     * Newest media files under {@code root}, including subfolders, capped at {@code limit}.
     */
    public static List<Path> newest(Path root, int limit) throws IOException {
        return newest(root, limit, GalleryMedia::isMedia);
    }

    /**
     * Newest still images under {@code root}. Videos are left out so an image picker
     * is not filled with the latest clips.
     */
    public static List<Path> newestImages(Path root, int limit) throws IOException {
        return newest(root, limit, GalleryMedia::isImage);
    }

    private static List<Path> newest(Path root, int limit, Predicate<String> nameFilter) throws IOException {
        if (root == null || limit <= 0 || !Files.isDirectory(root)) {
            return List.of();
        }
        PriorityQueue<Path> oldestFirst = new PriorityQueue<>(Comparator.comparingLong(GalleryMedia::modified));
        try (Stream<Path> walk = Files.walk(root, SCAN_DEPTH)) {
            walk.filter(Files::isRegularFile)
                    .filter(path -> nameFilter.test(path.getFileName().toString()))
                    .forEach(path -> {
                        oldestFirst.add(path);
                        if (oldestFirst.size() > limit) {
                            oldestFirst.poll();
                        }
                    });
        }
        List<Path> newestFirst = new ArrayList<>(oldestFirst);
        newestFirst.sort(Comparator.comparingLong(GalleryMedia::modified).reversed());
        return newestFirst;
    }

    private static long modified(Path path) {
        try {
            return Files.getLastModifiedTime(path).toMillis();
        } catch (IOException ex) {
            return 0L;
        }
    }

    private static String lower(String fileName) {
        return fileName == null ? "" : fileName.toLowerCase();
    }
}
