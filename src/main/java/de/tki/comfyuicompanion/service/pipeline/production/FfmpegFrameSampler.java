package de.tki.comfyuicompanion.service.pipeline.production;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pulls four grayscale frames through FFmpeg. An empty list means sampling was skipped.
 */
public final class FfmpegFrameSampler {

    private static final double[] POSITIONS = {0.10, 0.35, 0.65, 0.90};

    private final String ffmpegPath;
    private final ExternalCommand commands;

    public FfmpegFrameSampler(String ffmpegPath, ExternalCommand commands) {
        this.ffmpegPath = ffmpegPath == null || ffmpegPath.isBlank() ? "ffmpeg" : ffmpegPath;
        this.commands = commands;
    }

    public List<FrameSample> sample(Path media, double durationSeconds) {
        if (media == null || commands == null || durationSeconds <= 0) {
            return List.of();
        }
        List<FrameSample> samples = new ArrayList<>();
        for (double fraction : POSITIONS) {
            double at = Math.max(0, durationSeconds * fraction);
            FrameSample sample = one(media, at);
            if (sample != null) {
                samples.add(sample);
            }
        }
        return List.copyOf(samples);
    }

    private FrameSample one(Path media, double seconds) {
        String stamp = String.format(Locale.US, "%.3f", seconds);
        try {
            ExternalCommand.CommandResult result = commands.execute(List.of(
                    ffmpegPath, "-hide_banner", "-loglevel", "error",
                    "-ss", stamp, "-i", media.toAbsolutePath().toString(),
                    "-frames:v", "1", "-f", "rawvideo", "-pix_fmt", "gray", "-"), 8000);
            return FrameSample.fromGray(seconds, result.stdout());
        } catch (Exception ex) {
            return null;
        }
    }
}
