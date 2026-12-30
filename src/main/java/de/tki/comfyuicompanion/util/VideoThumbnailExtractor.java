package de.tki.comfyuicompanion.util;

import org.opencv.core.Mat;
import org.opencv.imgproc.Imgproc;
import org.opencv.videoio.VideoCapture;
import org.opencv.videoio.Videoio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.ImageIcon;
import javax.swing.SwingUtilities;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.File;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Extracts a still frame from a video file for the output gallery.
 * Uses OpenCV, which the companion already loads for frame chaining.
 */
public final class VideoThumbnailExtractor {

    private static final Logger logger = LoggerFactory.getLogger(VideoThumbnailExtractor.class);
    private static final int MAX_ENTRIES = 200;
    private static final Object CAPTURE_LOCK = new Object();

    private static final Map<String, ImageIcon> CACHE = Collections.synchronizedMap(
            new LinkedHashMap<>(32, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, ImageIcon> eldest) {
                    return size() > MAX_ENTRIES;
                }
            }
    );

    private VideoThumbnailExtractor() {
    }

    /**
     * Extracts a thumbnail from a video file at the specified time position.
     *
     * @param videoFile    the video file
     * @param targetWidth  target thumbnail width
     * @param targetHeight target thumbnail height
     * @param seekTimeMs   time position to extract the frame from, in milliseconds
     * @return ImageIcon with the thumbnail, or null if extraction failed
     */
    public static ImageIcon extractThumbnail(File videoFile, int targetWidth, int targetHeight, long seekTimeMs) {
        if (videoFile == null || !videoFile.isFile() || targetWidth <= 0 || targetHeight <= 0) {
            return null;
        }

        String key = cacheKey(videoFile, targetWidth, targetHeight, seekTimeMs);
        ImageIcon cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }

        BufferedImage frame = readFrame(videoFile, seekTimeMs);
        if (frame == null) {
            return null;
        }
        BufferedImage thumb = FastImageScaler.scale(frame, targetWidth, targetHeight, true);
        if (thumb == null) {
            return null;
        }
        ImageIcon icon = new ImageIcon(thumb);
        CACHE.put(key, icon);
        return icon;
    }

    /**
     * Loads a video thumbnail on a virtual thread and delivers it on the Swing EDT.
     */
    public static void loadAsync(File videoFile, int targetWidth, int targetHeight, Consumer<ImageIcon> onLoaded) {
        if (videoFile == null || onLoaded == null) {
            return;
        }
        String key = cacheKey(videoFile, targetWidth, targetHeight, 1000);
        ImageIcon cached = CACHE.get(key);
        if (cached != null) {
            SwingUtilities.invokeLater(() -> onLoaded.accept(cached));
            return;
        }
        Thread.ofVirtual().name("video-thumb-" + videoFile.getName()).start(() -> {
            ImageIcon icon = extractThumbnail(videoFile, targetWidth, targetHeight, 1000);
            SwingUtilities.invokeLater(() -> onLoaded.accept(icon));
        });
    }

    static void clearCache() {
        CACHE.clear();
    }

    private static BufferedImage readFrame(File videoFile, long seekTimeMs) {
        if (!OpenCvLoader.load()) {
            logger.debug("OpenCV unavailable, cannot thumbnail {}", videoFile.getName());
            return null;
        }

        synchronized (CAPTURE_LOCK) {
            VideoCapture capture = new VideoCapture(videoFile.getAbsolutePath());
            Mat frame = new Mat();
            Mat bgr = new Mat();
            try {
                if (!capture.isOpened()) {
                    logger.debug("Could not open video {}", videoFile.getAbsolutePath());
                    return null;
                }
                if (seekTimeMs > 0) {
                    capture.set(Videoio.CAP_PROP_POS_MSEC, seekTimeMs);
                }
                if (!capture.read(frame) || frame.empty()) {
                    capture.set(Videoio.CAP_PROP_POS_FRAMES, 0);
                    if (!capture.read(frame) || frame.empty()) {
                        return null;
                    }
                }
                return toBufferedImage(frame, bgr);
            } catch (Throwable t) {
                logger.debug("Video thumbnail failed for {}: {}", videoFile.getName(), t.getMessage());
                return null;
            } finally {
                frame.release();
                bgr.release();
                capture.release();
            }
        }
    }

    private static BufferedImage toBufferedImage(Mat frame, Mat bgr) {
        int channels = frame.channels();
        Mat source = frame;
        if (channels == 1) {
            Imgproc.cvtColor(frame, bgr, Imgproc.COLOR_GRAY2BGR);
            source = bgr;
        } else if (channels == 4) {
            Imgproc.cvtColor(frame, bgr, Imgproc.COLOR_BGRA2BGR);
            source = bgr;
        } else if (channels != 3) {
            return null;
        }

        int width = source.cols();
        int height = source.rows();
        if (width <= 0 || height <= 0) {
            return null;
        }
        byte[] pixels = new byte[width * height * 3];
        source.get(0, 0, pixels);
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_3BYTE_BGR);
        byte[] target = ((DataBufferByte) image.getRaster().getDataBuffer()).getData();
        System.arraycopy(pixels, 0, target, 0, Math.min(pixels.length, target.length));
        return image;
    }

    private static String cacheKey(File file, int width, int height, long seekTimeMs) {
        return file.getAbsolutePath() + "_" + file.lastModified() + "_" + width + "x" + height + "_" + seekTimeMs;
    }
}
