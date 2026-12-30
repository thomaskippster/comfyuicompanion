package de.tki.comfyuicompanion.service.companion;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Consumer;

/**
 * Forwards Pixel setup progress to the dashboard console and the application log.
 */
public final class PixelSetupLog {

    private static final Logger logger = LoggerFactory.getLogger(PixelSetupLog.class);
    private static final PixelProgressLines progress = new PixelProgressLines();
    private static volatile Consumer<String> sink = ignored -> {
    };

    private PixelSetupLog() {
    }

    /**
     * Sends later setup lines to the dashboard console.
     *
     * @param next console sink, or {@code null} to keep only the application log
     */
    public static void setSink(Consumer<String> next) {
        sink = next == null ? ignored -> {
        } : next;
    }

    /** Starts a new progress stream so later percent lines are not skipped. */
    public static synchronized void begin() {
        progress.reset();
    }

    /** Writes a German or English status line, depending on the desktop language. */
    public static void status(String german, String english) {
        line(PixelListenResult.germanUi() ? german : english);
    }

    /** Writes one already formatted setup line. */
    public static void line(String text) {
        if (text == null || text.isBlank()) {
            return;
        }
        String clean = text.replace('\r', ' ').trim();
        String formatted = clean.startsWith("[Pixel]") ? clean : "[Pixel] " + clean;
        logger.info(formatted);
        try {
            sink.accept(formatted + "\n");
        } catch (RuntimeException ex) {
            logger.debug("Pixel setup console skipped: {}", ex.getMessage());
        }
    }

    /** Forwards a raw installer or model-download line after stripping noise. */
    public static synchronized void raw(String text) {
        String visible = progress.accept(text);
        if (visible != null) {
            line(visible);
        }
    }
}
