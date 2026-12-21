package de.tki.comfyuicompanion.service.pipeline.production;

import de.tki.comfyuicompanion.domain.Scene;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Builds and reads an SRT cue sheet from scene narration.
 * The sheet is the inspectable subtitle artifact for a run.
 */
public final class SubtitleCueSheet {

    private static final Pattern STAMP = Pattern.compile(
            "(\\d+):(\\d+):(\\d+),(\\d+)\\s*-->\\s*(\\d+):(\\d+):(\\d+),(\\d+)");

    private SubtitleCueSheet() {
    }

    public static double sceneSeconds(Scene scene) {
        if (scene == null || scene.getEndFrame() <= scene.getStartFrame()) {
            return 0;
        }
        return (scene.getEndFrame() - scene.getStartFrame()) / ProductionPipelinePreset.TIMELINE_FPS;
    }

    public static String write(List<Scene> scenes) {
        if (scenes == null || scenes.isEmpty()) {
            return "";
        }
        StringBuilder srt = new StringBuilder();
        double cursor = 0;
        int index = 1;
        for (Scene scene : scenes) {
            double duration = sceneSeconds(scene);
            if (duration <= 0) {
                duration = 2.0;
            }
            double start = cursor;
            double end = cursor + duration;
            cursor = end;
            String narration = scene.getNarrationText() == null ? "" : scene.getNarrationText().trim();
            if (narration.isEmpty()) {
                continue;
            }
            srt.append(index++).append('\n');
            srt.append(stamp(start)).append(" --> ").append(stamp(end)).append('\n');
            srt.append(narration).append("\n\n");
        }
        return srt.toString();
    }

    public static List<Cue> parse(String srt) {
        if (srt == null || srt.isBlank()) {
            return List.of();
        }
        List<Cue> cues = new ArrayList<>();
        String[] blocks = srt.replace("\r\n", "\n").split("\\n\\s*\\n");
        int index = 1;
        for (String block : blocks) {
            String trimmed = block.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            Matcher matcher = STAMP.matcher(trimmed);
            if (!matcher.find()) {
                continue;
            }
            double start = clock(matcher.group(1), matcher.group(2), matcher.group(3), matcher.group(4));
            double end = clock(matcher.group(5), matcher.group(6), matcher.group(7), matcher.group(8));
            int textAt = matcher.end();
            String text = trimmed.substring(textAt).trim();
            if (text.isEmpty() || end <= start) {
                continue;
            }
            cues.add(new Cue(index++, start, end, text));
        }
        return List.copyOf(cues);
    }

    private static String stamp(double seconds) {
        int millis = Math.max(0, (int) Math.round(seconds * 1000));
        int hours = millis / 3_600_000;
        millis %= 3_600_000;
        int minutes = millis / 60_000;
        millis %= 60_000;
        int secs = millis / 1000;
        millis %= 1000;
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, secs, millis);
    }

    private static double clock(String hours, String minutes, String seconds, String millis) {
        return Integer.parseInt(hours) * 3600.0
                + Integer.parseInt(minutes) * 60.0
                + Integer.parseInt(seconds)
                + Integer.parseInt(millis) / 1000.0;
    }

    public record Cue(int index, double startSeconds, double endSeconds, String text) {
    }
}
