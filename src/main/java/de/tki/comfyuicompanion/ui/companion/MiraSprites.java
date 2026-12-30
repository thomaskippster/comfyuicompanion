package de.tki.comfyuicompanion.ui.companion;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Full-body frames with the magenta backdrop removed. Missing files fall back to a drawn puppet.
 */
public final class MiraSprites {

    public enum Frame {
        IDLE("/companion/pixel-full-idle.jpg"),
        BLINK("/companion/pixel-full-blink.jpg"),
        FLICKER("/companion/pixel-full-flicker.jpg"),
        THINK("/companion/pixel-full-think.jpg"),
        WALK_A("/companion/pixel-full-walk-a.jpg"),
        WALK_B("/companion/pixel-full-walk-b.jpg"),
        WALK_C("/companion/pixel-full-walk-c.jpg"),
        HOP("/companion/pixel-full-hop.jpg"),
        JUMP("/companion/pixel-full-jump.jpg"),
        WAVE("/companion/pixel-full-point.jpg"),
        TALK("/companion/pixel-full-talk.jpg");

        final String resource;

        Frame(String resource) {
            this.resource = resource;
        }
    }

    private static final int MAX_LONG_EDGE = 640;
    private static final int BACKGROUND_DISTANCE = 78;
    private static final int BACKGROUND_DISTANCE_SQ = BACKGROUND_DISTANCE * BACKGROUND_DISTANCE;
    private static final ConcurrentHashMap<String, BufferedImage> PREPARED = new ConcurrentHashMap<>();

    private final java.util.concurrent.ConcurrentHashMap<Frame, BufferedImage> frames = new java.util.concurrent.ConcurrentHashMap<>();
    private final CountDownLatch ready = new CountDownLatch(1);

    public MiraSprites() {
        this(null);
    }

    /** Loads frames off the caller thread and runs {@code onReady} once, possibly off the EDT. */
    MiraSprites(Runnable onReady) {
        Frame[] values = Frame.values();
        BufferedImage[] loaded = new BufferedImage[values.length];
        int threads = Math.max(1, Math.min(values.length, Runtime.getRuntime().availableProcessors()));
        ExecutorService pool = Executors.newFixedThreadPool(threads, runnable -> {
            Thread thread = new Thread(runnable, "pixel-sprites");
            thread.setDaemon(true);
            return thread;
        });
        List<Future<?>> jobs = new ArrayList<>();
        for (int i = 0; i < values.length; i++) {
            int index = i;
            jobs.add(pool.submit(() -> loaded[index] = prepared(values[index].resource)));
        }
        Thread.ofVirtual().name("pixel-sprites-join").start(() -> {
            try {
                for (Future<?> job : jobs) {
                    try {
                        job.get();
                    } catch (ExecutionException ignored) {
                        // A missing frame stays null and that pose falls back to the drawn puppet.
                    }
                }
                for (int i = 0; i < values.length; i++) {
                    if (loaded[i] != null) {
                        frames.put(values[i], loaded[i]);
                    }
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } finally {
                pool.shutdownNow();
                ready.countDown();
                if (onReady != null) {
                    onReady.run();
                }
            }
        });
    }

    /** Blocks until the background load has stored every frame it could decode. */
    public void awaitReady() throws InterruptedException {
        ready.await();
    }

    /**
     * Shared, display-sized frame. The overlay and the side portrait ask for the same files.
     */
    static BufferedImage prepared(String resource) {
        BufferedImage cached = PREPARED.get(resource);
        if (cached != null) {
            return cached;
        }
        BufferedImage created = prepare(resource);
        if (created == null) {
            return null;
        }
        BufferedImage raced = PREPARED.putIfAbsent(resource, created);
        return raced != null ? raced : created;
    }

    public BufferedImage image(Frame frame) {
        BufferedImage found = frames.get(frame);
        return found != null ? found : frames.get(Frame.IDLE);
    }

    public boolean hasFrames() {
        return frames.containsKey(Frame.IDLE);
    }

    static BufferedImage knockOutMagenta(BufferedImage source) {
        int width = source.getWidth();
        int height = source.getHeight();
        int[] pixels = source.getRGB(0, 0, width, height, null, 0, width);
        int background = averageCorner(pixels, width, height);
        boolean[] removed = new boolean[pixels.length];
        IntQueue queue = new IntQueue(pixels.length);
        for (int x = 0; x < width; x++) {
            offer(queue, removed, pixels, background, x);
            offer(queue, removed, pixels, background, (height - 1) * width + x);
        }
        for (int y = 0; y < height; y++) {
            offer(queue, removed, pixels, background, y * width);
            offer(queue, removed, pixels, background, y * width + width - 1);
        }
        int[] dx = {1, -1, 0, 0};
        int[] dy = {0, 0, 1, -1};
        while (!queue.isEmpty()) {
            int index = queue.remove();
            int x = index % width;
            int y = index / width;
            for (int dir = 0; dir < 4; dir++) {
                int nx = x + dx[dir];
                int ny = y + dy[dir];
                if (nx < 0 || ny < 0 || nx >= width || ny >= height) {
                    continue;
                }
                offer(queue, removed, pixels, background, ny * width + nx);
            }
        }
        for (int i = 0; i < pixels.length; i++) {
            if (!removed[i] && (distanceSq(pixels[i], background) <= BACKGROUND_DISTANCE_SQ || magentaFamily(pixels[i]))) {
                removed[i] = true;
            }
        }
        keepLargest(removed, width, height);
        int minX = width;
        int minY = height;
        int maxX = 0;
        int maxY = 0;
        int[] argb = new int[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            if (removed[i]) {
                argb[i] = 0;
                continue;
            }
            int alpha = fringeAlpha(removed, i, width, height, pixels[i], background);
            argb[i] = (alpha << 24) | (pixels[i] & 0x00FFFFFF);
            if (alpha > 24) {
                int x = i % width;
                int y = i / width;
                minX = Math.min(minX, x);
                minY = Math.min(minY, y);
                maxX = Math.max(maxX, x);
                maxY = Math.max(maxY, y);
            }
        }
        if (maxX <= minX || maxY <= minY) {
            return source;
        }
        int pad = 2;
        minX = Math.max(0, minX - pad);
        minY = Math.max(0, minY - pad);
        maxX = Math.min(width - 1, maxX + pad);
        maxY = Math.min(height - 1, maxY + pad);
        int cropW = maxX - minX + 1;
        int cropH = maxY - minY + 1;
        BufferedImage cropped = new BufferedImage(cropW, cropH, BufferedImage.TYPE_INT_ARGB);
        cropped.setRGB(0, 0, cropW, cropH, argb, minY * width + minX, width);
        return cropped;
    }

    private static void keepLargest(boolean[] removed, int width, int height) {
        int best = -1;
        int bestSize = 0;
        boolean[] seen = new boolean[removed.length];
        IntQueue queue = new IntQueue(removed.length);
        for (int i = 0; i < removed.length; i++) {
            if (removed[i] || seen[i]) {
                continue;
            }
            int size = 0;
            int seed = i;
            queue.clear();
            queue.add(i);
            seen[i] = true;
            while (!queue.isEmpty()) {
                int index = queue.remove();
                size++;
                int x = index % width;
                int y = index / width;
                if (x + 1 < width) {
                    visit(queue, seen, removed, index + 1);
                }
                if (x > 0) {
                    visit(queue, seen, removed, index - 1);
                }
                if (y + 1 < height) {
                    visit(queue, seen, removed, index + width);
                }
                if (y > 0) {
                    visit(queue, seen, removed, index - width);
                }
            }
            if (size > bestSize) {
                bestSize = size;
                best = seed;
            }
        }
        if (best < 0) {
            return;
        }
        boolean[] keep = new boolean[removed.length];
        queue.clear();
        queue.add(best);
        keep[best] = true;
        while (!queue.isEmpty()) {
            int index = queue.remove();
            int x = index % width;
            int y = index / width;
            if (x + 1 < width) {
                hold(queue, keep, removed, index + 1);
            }
            if (x > 0) {
                hold(queue, keep, removed, index - 1);
            }
            if (y + 1 < height) {
                hold(queue, keep, removed, index + width);
            }
            if (y > 0) {
                hold(queue, keep, removed, index - width);
            }
        }
        for (int i = 0; i < removed.length; i++) {
            if (!removed[i] && !keep[i]) {
                removed[i] = true;
            }
        }
    }

    private static void visit(IntQueue queue, boolean[] seen, boolean[] removed, int index) {
        if (!seen[index] && !removed[index]) {
            seen[index] = true;
            queue.add(index);
        }
    }

    private static void hold(IntQueue queue, boolean[] keep, boolean[] removed, int index) {
        if (!keep[index] && !removed[index]) {
            keep[index] = true;
            queue.add(index);
        }
    }

    private static void offer(IntQueue queue, boolean[] removed, int[] pixels, int background, int index) {
        if (index < 0 || index >= pixels.length || removed[index]) {
            return;
        }
        if (distanceSq(pixels[index], background) > BACKGROUND_DISTANCE_SQ) {
            return;
        }
        removed[index] = true;
        queue.add(index);
    }

    private static int fringeAlpha(boolean[] removed, int index, int width, int height, int pixel, int background) {
        int x = index % width;
        int y = index / width;
        boolean touches = false;
        for (int ny = Math.max(0, y - 1); ny <= Math.min(height - 1, y + 1) && !touches; ny++) {
            for (int nx = Math.max(0, x - 1); nx <= Math.min(width - 1, x + 1); nx++) {
                if (removed[ny * width + nx]) {
                    touches = true;
                    break;
                }
            }
        }
        if (!touches) {
            return 255;
        }
        int distanceSq = distanceSq(pixel, background);
        if (distanceSq >= BACKGROUND_DISTANCE_SQ) {
            return 255;
        }
        int distance = (int) Math.sqrt(distanceSq);
        return Math.max(0, Math.min(255, (distance * 255) / BACKGROUND_DISTANCE));
    }

    private static int averageCorner(int[] pixels, int width, int height) {
        int[] samples = {
                pixels[0],
                pixels[width - 1],
                pixels[(height - 1) * width],
                pixels[height * width - 1]
        };
        int r = 0;
        int g = 0;
        int b = 0;
        for (int sample : samples) {
            r += (sample >> 16) & 0xFF;
            g += (sample >> 8) & 0xFF;
            b += sample & 0xFF;
        }
        return ((r / samples.length) << 16) | ((g / samples.length) << 8) | (b / samples.length);
    }

    private static boolean magentaFamily(int pixel) {
        int red = (pixel >> 16) & 0xFF;
        int green = (pixel >> 8) & 0xFF;
        int blue = pixel & 0xFF;
        return green < 150 && red > green + 40 && blue > green + 25 && red > 80 && blue > 45;
    }

    private static int distanceSq(int left, int right) {
        int dr = ((left >> 16) & 0xFF) - ((right >> 16) & 0xFF);
        int dg = ((left >> 8) & 0xFF) - ((right >> 8) & 0xFF);
        int db = (left & 0xFF) - (right & 0xFF);
        return dr * dr + dg * dg + db * db;
    }

    private static BufferedImage prepare(String resource) {
        BufferedImage stored = readCache(resource);
        if (stored != null) {
            return stored;
        }
        BufferedImage source = read(resource);
        if (source == null) {
            return null;
        }
        BufferedImage keyed = knockOutMagenta(fit(source, MAX_LONG_EDGE));
        writeCache(resource, keyed);
        return keyed;
    }

    private static BufferedImage fit(BufferedImage source, int maxLongEdge) {
        int width = source.getWidth();
        int height = source.getHeight();
        int longest = Math.max(width, height);
        if (longest <= maxLongEdge) {
            return source;
        }
        double scale = maxLongEdge / (double) longest;
        int targetW = Math.max(1, (int) Math.round(width * scale));
        int targetH = Math.max(1, (int) Math.round(height * scale));
        BufferedImage scaled = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(source, 0, 0, targetW, targetH, null);
        g.dispose();
        return scaled;
    }

    private static Path cacheFile(String resource) {
        String name = resource.substring(resource.lastIndexOf('/') + 1);
        int dot = name.lastIndexOf('.');
        String stem = dot > 0 ? name.substring(0, dot) : name;
        return Path.of(System.getProperty("user.home"), ".comfyuicompanion", "cache", "pixel-sprites-v1", stem + ".png");
    }

    private static BufferedImage readCache(String resource) {
        try {
            Path file = cacheFile(resource);
            if (!Files.isRegularFile(file)) {
                return null;
            }
            return ImageIO.read(file.toFile());
        } catch (IOException ex) {
            return null;
        }
    }

    private static void writeCache(String resource, BufferedImage image) {
        Path file = cacheFile(resource);
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.createDirectories(file.getParent());
            if (!ImageIO.write(image, "png", temporary.toFile())) {
                return;
            }
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException ex) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ignored) {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException ignoredToo) {
                // The next launch simply rebuilds the frame.
            }
        }
    }

    private static BufferedImage read(String resource) {
        try (InputStream in = MiraSprites.class.getResourceAsStream(resource)) {
            if (in == null) {
                return null;
            }
            return ImageIO.read(in);
        } catch (IOException ex) {
            return null;
        }
    }

    private static final class IntQueue {
        private final int[] data;
        private int head;
        private int tail;

        IntQueue(int capacity) {
            data = new int[capacity];
        }

        void add(int value) {
            data[tail++] = value;
        }

        int remove() {
            return data[head++];
        }

        boolean isEmpty() {
            return head == tail;
        }

        void clear() {
            head = 0;
            tail = 0;
        }
    }
}
