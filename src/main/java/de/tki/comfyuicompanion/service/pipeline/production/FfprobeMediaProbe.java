package de.tki.comfyuicompanion.service.pipeline.production;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads container, stream, and loudness facts. A missing ffprobe binary becomes
 * an unavailable inspection instead of a failed render.
 */
public final class FfprobeMediaProbe {

    private static final Pattern DURATION = Pattern.compile("Duration:\\s*(\\d+):(\\d+):(\\d+(?:\\.\\d+)?)");
    private static final Pattern VIDEO = Pattern.compile("Video:\\s*([A-Za-z0-9_]+)");
    private static final Pattern AUDIO = Pattern.compile("Audio:\\s*([A-Za-z0-9_]+)");
    private static final Pattern SIZE = Pattern.compile("(\\d{2,5})x(\\d{2,5})");
    private static final Pattern MEAN = Pattern.compile("mean_volume:\\s*(-?[0-9.]+)\\s*dB");
    private static final Pattern MAX = Pattern.compile("max_volume:\\s*(-?[0-9.]+)\\s*dB");

    private final String ffmpegPath;
    private final ExternalCommand commands;

    public FfprobeMediaProbe(String ffmpegPath, ExternalCommand commands) {
        this.ffmpegPath = ffmpegPath == null || ffmpegPath.isBlank() ? "ffmpeg" : ffmpegPath;
        this.commands = commands;
    }

    public MediaInspection inspect(Path media) {
        if (media == null) {
            return MediaInspection.unavailable("No media path was provided.", false, 0);
        }
        if (!media.toFile().isFile()) {
            return MediaInspection.missing(media.toString());
        }
        long bytes = media.toFile().length();
        if (commands == null) {
            return MediaInspection.unavailable("No probe command runner is configured.", true, bytes);
        }
        MediaInspection inspection = probeWithFfprobe(media, bytes);
        if (inspection == null) {
            inspection = probeWithFfmpeg(media, bytes);
        }
        if (inspection == null) {
            return MediaInspection.unavailable("FFmpeg and ffprobe did not return stream metadata.", true, bytes);
        }
        return withLoudness(media, inspection);
    }

    private MediaInspection probeWithFfprobe(Path media, long bytes) {
        String ffprobe = ProductionEnvironment.ffprobePath(ffmpegPath);
        try {
            ExternalCommand.CommandResult result = commands.execute(List.of(
                    ffprobe, "-v", "quiet", "-print_format", "json", "-show_format", "-show_streams",
                    media.toAbsolutePath().toString()), 8000);
            if (result.timedOut() || result.stdoutText().isBlank() || !result.stdoutText().contains("{")) {
                return null;
            }
            return parseJson(result.stdoutText(), bytes);
        } catch (Exception ex) {
            return null;
        }
    }

    private MediaInspection probeWithFfmpeg(Path media, long bytes) {
        try {
            ExternalCommand.CommandResult result = commands.execute(List.of(
                    ffmpegPath, "-hide_banner", "-i", media.toAbsolutePath().toString()), 8000);
            String text = result.combinedText();
            if (!text.contains("Duration:")) {
                return null;
            }
            return parseBanner(text, bytes);
        } catch (Exception ex) {
            return null;
        }
    }

    private MediaInspection withLoudness(Path media, MediaInspection inspection) {
        try {
            ExternalCommand.CommandResult result = commands.execute(List.of(
                    ffmpegPath, "-hide_banner", "-i", media.toAbsolutePath().toString(),
                    "-af", "volumedetect", "-f", "null", "-"), 12000);
            String text = result.combinedText();
            Double mean = firstDouble(MEAN, text);
            Double max = firstDouble(MAX, text);
            if (mean == null && max == null) {
                return inspection;
            }
            return inspection.withLevels(mean, max);
        } catch (Exception ex) {
            return inspection;
        }
    }

    static MediaInspection parseJson(String json, long bytes) {
        JSONObject root = new JSONObject(json);
        boolean hasVideo = false;
        boolean hasAudio = false;
        String videoCodec = "";
        String audioCodec = "";
        Integer width = null;
        Integer height = null;
        JSONArray streams = root.optJSONArray("streams");
        if (streams != null) {
            for (int i = 0; i < streams.length(); i++) {
                JSONObject stream = streams.optJSONObject(i);
                if (stream == null) {
                    continue;
                }
                String type = stream.optString("codec_type", "");
                if ("video".equals(type)) {
                    hasVideo = true;
                    videoCodec = stream.optString("codec_name", "");
                    if (stream.has("width")) {
                        width = stream.optInt("width");
                    }
                    if (stream.has("height")) {
                        height = stream.optInt("height");
                    }
                } else if ("audio".equals(type)) {
                    hasAudio = true;
                    audioCodec = stream.optString("codec_name", "");
                }
            }
        }
        Double duration = null;
        JSONObject format = root.optJSONObject("format");
        if (format != null && !format.optString("duration", "").isBlank()) {
            duration = parseDouble(format.optString("duration"));
        }
        if (!hasVideo && !hasAudio && duration == null) {
            return null;
        }
        return new MediaInspection(true, "", true, bytes, hasVideo, hasAudio, videoCodec, audioCodec,
                duration, null, null, width, height);
    }

    static MediaInspection parseBanner(String text, long bytes) {
        Matcher duration = DURATION.matcher(text);
        Double seconds = null;
        if (duration.find()) {
            double hours = Double.parseDouble(duration.group(1));
            double minutes = Double.parseDouble(duration.group(2));
            double secs = Double.parseDouble(duration.group(3));
            seconds = hours * 3600 + minutes * 60 + secs;
        }
        String videoCodec = group(VIDEO, text);
        String audioCodec = group(AUDIO, text);
        Integer width = null;
        Integer height = null;
        Matcher size = SIZE.matcher(text);
        if (size.find()) {
            width = Integer.parseInt(size.group(1));
            height = Integer.parseInt(size.group(2));
        }
        return new MediaInspection(true, "", true, bytes, !videoCodec.isBlank(), !audioCodec.isBlank(),
                videoCodec, audioCodec, seconds, null, null, width, height);
    }

    private static String group(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? matcher.group(1) : "";
    }

    private static Double firstDouble(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        return parseDouble(matcher.group(1));
    }

    private static Double parseDouble(String raw) {
        try {
            return Double.parseDouble(raw);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
