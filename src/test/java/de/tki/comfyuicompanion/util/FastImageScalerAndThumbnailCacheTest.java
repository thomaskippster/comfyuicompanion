package de.tki.comfyuicompanion.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests verifying the high-performance FastImageScaler and ThumbnailCache.
 */
public class FastImageScalerAndThumbnailCacheTest {

    @Test
    @DisplayName("FastImageScaler correctly scales BufferedImage with high quality and fast modes")
    void testFastImageScaler() {
        BufferedImage original = new BufferedImage(500, 300, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = original.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, 500, 300);
        g.dispose();

        // Smooth mode
        BufferedImage scaledSmooth = FastImageScaler.scale(original, 100, 60, true);
        assertNotNull(scaledSmooth);
        assertEquals(100, scaledSmooth.getWidth());
        assertEquals(60, scaledSmooth.getHeight());

        // Fast mode
        BufferedImage scaledFast = FastImageScaler.scale(original, 50, 30, false);
        assertNotNull(scaledFast);
        assertEquals(50, scaledFast.getWidth());
        assertEquals(30, scaledFast.getHeight());

        // Null and invalid dimensions safety
        assertNull(FastImageScaler.scale(null, 100, 100, true));
        assertNull(FastImageScaler.scale(original, 0, 100, true));
        assertNull(FastImageScaler.scale(original, 100, -5, true));
    }

    @Test
    @DisplayName("ThumbnailCache caches thumbnails in memory and returns identical instances")
    void testThumbnailCache(@TempDir Path tempDir) throws IOException, InterruptedException {
        File sampleImg = tempDir.resolve("cache_test.png").toFile();
        BufferedImage img = new BufferedImage(200, 200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.BLUE);
        g.fillRect(0, 0, 200, 200);
        g.dispose();
        assertTrue(ImageIO.write(img, "png", sampleImg));

        ThumbnailCache.clear();

        ImageIcon first = ThumbnailCache.getOrCreate(sampleImg, 64, 64);
        assertNotNull(first);
        assertEquals(64, first.getIconWidth());
        assertEquals(64, first.getIconHeight());

        // Second call should return cached instance immediately
        ImageIcon second = ThumbnailCache.getOrCreate(sampleImg, 64, 64);
        assertSame(first, second, "Should return cached ImageIcon instance");

        // Async load
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<ImageIcon> asyncResult = new AtomicReference<>();
        ThumbnailCache.loadAsync(sampleImg, 64, 64, icon -> {
            asyncResult.set(icon);
            latch.countDown();
        });

        assertTrue(latch.await(2, TimeUnit.SECONDS));
        assertSame(first, asyncResult.get());
    }

    @Test
    @DisplayName("ThumbnailCache still notifies the caller when a preview cannot be decoded")
    void testThumbnailCacheReportsDecodeFailure(@TempDir Path tempDir) throws IOException, InterruptedException {
        File junk = tempDir.resolve("broken.webp").toFile();
        assertTrue(junk.createNewFile());
        Files.writeString(junk.toPath(), "not an image");

        ThumbnailCache.clear();
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<ImageIcon> asyncResult = new AtomicReference<>(new ImageIcon());
        ThumbnailCache.loadAsync(junk, 64, 64, icon -> {
            asyncResult.set(icon);
            latch.countDown();
        });

        assertTrue(latch.await(2, TimeUnit.SECONDS));
        assertNull(asyncResult.get());
    }

    @Test
    @DisplayName("ThumbnailCache downsamples large images instead of decoding full resolution")
    void testThumbnailCacheDownsamplesLargeImages(@TempDir Path tempDir) throws IOException {
        File sampleImg = tempDir.resolve("large.png").toFile();
        BufferedImage img = new BufferedImage(1600, 1200, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.GREEN);
        g.fillRect(0, 0, 1600, 1200);
        g.dispose();
        assertTrue(ImageIO.write(img, "png", sampleImg));

        ThumbnailCache.clear();
        BufferedImage decoded = ThumbnailCache.readDownsampled(sampleImg, 64, 64);
        assertNotNull(decoded);
        assertTrue(decoded.getWidth() <= 400, "subsampled width should be far below original");
        assertTrue(decoded.getHeight() <= 300, "subsampled height should be far below original");

        ImageIcon thumb = ThumbnailCache.getOrCreate(sampleImg, 64, 64);
        assertNotNull(thumb);
        assertEquals(64, thumb.getIconWidth());
        assertEquals(64, thumb.getIconHeight());
    }
}
