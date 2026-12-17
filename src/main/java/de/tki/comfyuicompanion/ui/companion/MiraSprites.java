package de.tki.comfyuicompanion.ui.companion;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.Map;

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

    private final Map<Frame, BufferedImage> frames = new EnumMap<>(Frame.class);

    public MiraSprites() {
        for (Frame frame : Frame.values()) {
            BufferedImage image = read(frame.resource);
            if (image != null) {
                frames.put(frame, knockOutMagenta(image));
            }
        }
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
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int x = 0; x < width; x++) {
            offer(queue, removed, pixels, background, x, width);
            offer(queue, removed, pixels, background, (height - 1) * width + x, width);
        }
        for (int y = 0; y < height; y++) {
            offer(queue, removed, pixels, background, y * width, width);
            offer(queue, removed, pixels, background, y * width + width - 1, width);
        }
        int[] dx = {1, -1, 0, 0};
        int[] dy = {0, 0, 1, -1};
        while (!queue.isEmpty()) {
            int index = queue.removeFirst();
            int x = index % width;
            int y = index / width;
            for (int dir = 0; dir < 4; dir++) {
                int nx = x + dx[dir];
                int ny = y + dy[dir];
                if (nx < 0 || ny < 0 || nx >= width || ny >= height) {
                    continue;
                }
                offer(queue, removed, pixels, background, ny * width + nx, width);
            }
        }
        for (int i = 0; i < pixels.length; i++) {
            if (!removed[i] && (distance(pixels[i], background) <= 78 || magentaFamily(pixels[i]))) {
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
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int i = 0; i < removed.length; i++) {
            if (removed[i] || seen[i]) {
                continue;
            }
            int size = 0;
            int seed = i;
            queue.add(i);
            seen[i] = true;
            while (!queue.isEmpty()) {
                int index = queue.removeFirst();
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
        queue.add(best);
        keep[best] = true;
        while (!queue.isEmpty()) {
            int index = queue.removeFirst();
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

    private static void visit(ArrayDeque<Integer> queue, boolean[] seen, boolean[] removed, int index) {
        if (!seen[index] && !removed[index]) {
            seen[index] = true;
            queue.addLast(index);
        }
    }

    private static void hold(ArrayDeque<Integer> queue, boolean[] keep, boolean[] removed, int index) {
        if (!keep[index] && !removed[index]) {
            keep[index] = true;
            queue.addLast(index);
        }
    }

    private static void offer(ArrayDeque<Integer> queue, boolean[] removed, int[] pixels, int background, int index, int width) {
        if (index < 0 || index >= pixels.length || removed[index]) {
            return;
        }
        if (distance(pixels[index], background) > 78) {
            return;
        }
        removed[index] = true;
        queue.addLast(index);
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
        int distance = distance(pixel, background);
        if (distance >= 78) {
            return 255;
        }
        return Math.max(0, Math.min(255, (distance * 255) / 78));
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

    private static int distance(int left, int right) {
        int dr = ((left >> 16) & 0xFF) - ((right >> 16) & 0xFF);
        int dg = ((left >> 8) & 0xFF) - ((right >> 8) & 0xFF);
        int db = (left & 0xFF) - (right & 0xFF);
        return (int) Math.sqrt(dr * dr + dg * dg + db * db);
    }

    private static BufferedImage read(String resource) {
        try (var in = MiraSprites.class.getResourceAsStream(resource)) {
            if (in == null) {
                return null;
            }
            return ImageIO.read(in);
        } catch (IOException ex) {
            return null;
        }
    }
}
