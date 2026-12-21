package de.tki.comfyuicompanion.service.pipeline.production;

import java.io.File;
import java.util.List;
import java.util.Locale;

/**
 * Locates FFmpeg and ffprobe without assuming either tool is installed.
 */
public final class ProductionEnvironment {

    private ProductionEnvironment() {
    }

    public static String ffprobePath(String ffmpegPath) {
        if (ffmpegPath == null || ffmpegPath.isBlank() || "ffmpeg".equals(ffmpegPath)) {
            return "ffprobe";
        }
        File ffmpeg = new File(ffmpegPath);
        File parent = ffmpeg.getParentFile();
        boolean windows = ffmpegPath.toLowerCase(Locale.ROOT).endsWith(".exe");
        String name = windows ? "ffprobe.exe" : "ffprobe";
        if (parent != null) {
            return new File(parent, name).getAbsolutePath();
        }
        return ffmpegPath.replace("ffmpeg.exe", "ffprobe.exe").replace("ffmpeg", "ffprobe");
    }

    /**
     * @return true when the path is the PATH alias or an executable file
     */
    public static boolean looksPresent(String path) {
        if (path == null || path.isBlank()) {
            return false;
        }
        if ("ffmpeg".equals(path) || "ffprobe".equals(path)) {
            return true;
        }
        File file = new File(path);
        return file.isFile() && file.canExecute();
    }

    /**
     * Distinguishes a missing binary from a tool that did not answer in time.
     * Only {@link ToolCheck#MISSING} should block stitching.
     */
    public static ToolCheck check(String path, ExternalCommand commands) {
        if (path == null || path.isBlank()) {
            return ToolCheck.MISSING;
        }
        boolean alias = "ffmpeg".equals(path) || "ffprobe".equals(path);
        if (!alias && !new File(path).isFile()) {
            return ToolCheck.MISSING;
        }
        if (commands == null) {
            return alias || new File(path).canExecute() ? ToolCheck.UNKNOWN : ToolCheck.MISSING;
        }
        try {
            ExternalCommand.CommandResult result = commands.execute(List.of(path, "-version"), 3000);
            if (result.timedOut()) {
                return ToolCheck.UNKNOWN;
            }
            return result.exitCode() == 0 ? ToolCheck.READY : ToolCheck.MISSING;
        } catch (Exception ex) {
            return ToolCheck.MISSING;
        }
    }

    public enum ToolCheck {
        READY,
        MISSING,
        UNKNOWN
    }
}
