package de.tki.comfyuicompanion.service.pipeline.production;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Reviews a finished master before Video Architect presents it as done.
 * Missing optional tools produce warnings. A broken file, a missing video
 * stream, a near-zero duration, or mostly black frames fail and can be retried.
 */
public final class RenderQualityGate {

    private static final Set<String> KNOWN_CODECS = Set.of(
            "h264", "avc", "hevc", "h265", "vp9", "av1", "mpeg4", "prores", "mjpeg");

    private RenderQualityGate() {
    }

    public static QualityReport review(QualityInput input) {
        List<QualityFinding> findings = new ArrayList<>();
        boolean retry = false;
        ProductionPipelinePreset preset = input.preset() == null
                ? ProductionPipelinePreset.CINEMATIC : input.preset();
        MediaInspection media = input.media();
        if (media == null) {
            media = MediaInspection.unavailable("No media inspection was provided.", false, 0);
        }

        if (!media.filePresent() || media.bytes() < 1024) {
            findings.add(new QualityFinding("FILE", QualityLevel.FAIL,
                    "The master file is missing or smaller than 1 KB."));
            retry = true;
        }
        if (!media.available()) {
            findings.add(new QualityFinding("PROBE", QualityLevel.WARN,
                    media.unavailableReason().isBlank()
                            ? "Stream checks were skipped because ffprobe did not return metadata."
                            : media.unavailableReason()));
        } else {
            if (!media.hasVideo()) {
                findings.add(new QualityFinding("VIDEO", QualityLevel.FAIL, "The master has no video stream."));
                retry = true;
            } else if (media.videoCodec().isBlank()) {
                findings.add(new QualityFinding("CODEC", QualityLevel.WARN, "The video codec was not reported."));
            } else if (!KNOWN_CODECS.contains(media.videoCodec().toLowerCase(Locale.ROOT))) {
                findings.add(new QualityFinding("CODEC", QualityLevel.WARN,
                        "Unusual video codec " + media.videoCodec() + "."));
            }
            if (media.durationSeconds() == null || media.durationSeconds() <= 0.05) {
                findings.add(new QualityFinding("DURATION", QualityLevel.FAIL, "The master duration is zero."));
                retry = true;
            } else {
                retry |= checkDuration(findings, media.durationSeconds(), input.plannedDurationSeconds());
                checkAlignment(findings, media.durationSeconds(), input.sceneDurations());
            }
            checkAudio(findings, preset, media);
        }

        retry |= checkFrames(findings, preset, input.frames());
        checkSubtitles(findings, preset, input.narrationLines(), input.subtitleText());

        QualityLevel verdict = QualityLevel.PASS;
        for (QualityFinding finding : findings) {
            if (finding.level() == QualityLevel.FAIL) {
                verdict = QualityLevel.FAIL;
                break;
            }
            if (finding.level() == QualityLevel.WARN) {
                verdict = QualityLevel.WARN;
            }
        }
        return new QualityReport(verdict, verdict == QualityLevel.FAIL && retry, List.copyOf(findings));
    }

    private static boolean checkDuration(List<QualityFinding> findings, double actual, double planned) {
        if (planned >= 2.0 && actual < 0.35) {
            findings.add(new QualityFinding("DURATION", QualityLevel.FAIL,
                    String.format(Locale.US, "The master is only %.2f s against a plan of %.0f s.", actual, planned)));
            return true;
        }
        if (planned > 0) {
            double ratio = actual / planned;
            if (ratio < 0.55 || ratio > 1.80) {
                findings.add(new QualityFinding("DURATION", QualityLevel.WARN,
                        String.format(Locale.US, "Duration is %.1f s against a plan of %.0f s.", actual, planned)));
            }
        }
        return false;
    }

    private static void checkAlignment(List<QualityFinding> findings, double masterSeconds, List<Double> sceneDurations) {
        if (sceneDurations == null || sceneDurations.isEmpty()) {
            return;
        }
        double sum = 0;
        for (Double duration : sceneDurations) {
            if (duration != null && duration > 0) {
                sum += duration;
            }
        }
        if (sum <= 0) {
            return;
        }
        double tolerance = Math.max(1.5, masterSeconds * 0.25);
        if (Math.abs(sum - masterSeconds) > tolerance) {
            findings.add(new QualityFinding("ALIGNMENT", QualityLevel.WARN,
                    String.format(Locale.US, "Scene lengths add up to %.1f s and the master is %.1f s.", sum, masterSeconds)));
        }
    }

    private static void checkAudio(List<QualityFinding> findings, ProductionPipelinePreset preset, MediaInspection media) {
        if (!preset.expectsAudibleBed()) {
            return;
        }
        if (!media.hasAudio()) {
            findings.add(new QualityFinding("AUDIO", QualityLevel.WARN,
                    preset.label() + " expects an audible bed, and the master has no audio stream."));
            return;
        }
        if (media.meanVolumeDb() != null && media.meanVolumeDb() < -48.0) {
            findings.add(new QualityFinding("SILENCE", QualityLevel.WARN,
                    String.format(Locale.US, "Mean loudness is %.1f dB, which is effectively silent.", media.meanVolumeDb())));
        }
        if (media.maxVolumeDb() != null && media.maxVolumeDb() > -1.0) {
            findings.add(new QualityFinding("CLIPPING", QualityLevel.WARN,
                    String.format(Locale.US, "Peak loudness is %.1f dB and may be clipping.", media.maxVolumeDb())));
        }
    }

    private static boolean checkFrames(List<QualityFinding> findings, ProductionPipelinePreset preset, List<FrameSample> frames) {
        if (frames == null || frames.isEmpty()) {
            findings.add(new QualityFinding("FRAMES", QualityLevel.WARN,
                    "Frame sampling returned no images, so black-frame and freeze checks were skipped."));
            return false;
        }
        if (frames.size() < 3) {
            findings.add(new QualityFinding("FRAMES", QualityLevel.WARN,
                    "Only " + frames.size() + " frame(s) were sampled."));
            return false;
        }
        int dark = 0;
        boolean same = true;
        String signature = frames.get(0).signature();
        double luminance = 0;
        for (FrameSample frame : frames) {
            luminance += frame.meanLuminance();
            if (frame.meanLuminance() < 12.0) {
                dark++;
            }
            if (signature == null || !signature.equals(frame.signature())) {
                same = false;
            }
        }
        if (dark * 2 >= frames.size()) {
            findings.add(new QualityFinding("BLACK", QualityLevel.FAIL,
                    dark + " of " + frames.size() + " sampled frames are near black."));
            return true;
        }
        if (same && luminance / frames.size() > 16.0) {
            String message = preset.motionLed()
                    ? "Sampled frames are identical on a motion-led preset. The shot may be frozen."
                    : "Sampled frames are identical. A held card can be intentional, so confirm the still.";
            findings.add(new QualityFinding("FREEZE", QualityLevel.WARN, message));
        }
        return false;
    }

    private static void checkSubtitles(List<QualityFinding> findings, ProductionPipelinePreset preset,
                                       List<String> narrationLines, String subtitleText) {
        List<String> narration = new ArrayList<>();
        if (narrationLines != null) {
            for (String line : narrationLines) {
                if (line != null && !line.isBlank()) {
                    narration.add(line.trim());
                }
            }
        }
        if (preset.subtitlesExpected() && narration.isEmpty()) {
            findings.add(new QualityFinding("SUBTITLE", QualityLevel.WARN,
                    preset.label() + " expects subtitles, but no narration lines were produced."));
            return;
        }
        if (narration.isEmpty()) {
            return;
        }
        List<SubtitleCueSheet.Cue> cues = SubtitleCueSheet.parse(subtitleText);
        if (cues.isEmpty()) {
            findings.add(new QualityFinding("SUBTITLE", QualityLevel.WARN,
                    "Narration exists, but the subtitle cue sheet has no cues."));
            return;
        }
        if (Math.abs(cues.size() - narration.size()) > Math.max(1, narration.size() / 2)) {
            findings.add(new QualityFinding("SUBTITLE", QualityLevel.WARN,
                    "Subtitle cues (" + cues.size() + ") do not line up with narration lines (" + narration.size() + ")."));
        }
        String joined = subtitleText.toLowerCase(Locale.ROOT);
        int missing = 0;
        for (String line : narration) {
            String probe = line.toLowerCase(Locale.ROOT);
            String token = probe.length() > 12 ? probe.substring(0, 12) : probe;
            if (!joined.contains(token)) {
                missing++;
            }
        }
        if (missing > 0) {
            findings.add(new QualityFinding("SUBTITLE", QualityLevel.WARN,
                    missing + " narration line(s) are absent from the cue sheet."));
        }
    }

    /**
     * @param preset active production shape
     * @param media probe of the master file
     * @param frames optional grayscale samples
     * @param narrationLines scene narration, including blanks
     * @param subtitleText SRT text, or blank
     * @param plannedDurationSeconds expected master length
     * @param sceneCount planned scene count
     * @param sceneDurations per-scene lengths in seconds
     */
    public record QualityInput(ProductionPipelinePreset preset,
                               MediaInspection media,
                               List<FrameSample> frames,
                               List<String> narrationLines,
                               String subtitleText,
                               double plannedDurationSeconds,
                               int sceneCount,
                               List<Double> sceneDurations) {
    }

    public enum QualityLevel {
        PASS, WARN, FAIL
    }

    public record QualityFinding(String code, QualityLevel level, String message) {
    }

    public record QualityReport(QualityLevel verdict, boolean retryCompose, List<QualityFinding> findings) {
        public String summary() {
            if (findings.isEmpty()) {
                return verdict + ". Streams, duration, frames, audio, and subtitles are within the preset.";
            }
            StringBuilder text = new StringBuilder(verdict.name());
            for (QualityFinding finding : findings) {
                text.append(". ").append(finding.level()).append(' ').append(finding.message());
            }
            return text.toString();
        }

        public List<String> consoleLines() {
            List<String> lines = new ArrayList<>();
            lines.add("Quality review: " + verdict);
            if (findings.isEmpty()) {
                lines.add("PASS: streams, duration, frames, audio, and subtitles are within the preset.");
                return List.copyOf(lines);
            }
            for (QualityFinding finding : findings) {
                lines.add(finding.level() + " " + finding.code() + ": " + finding.message());
            }
            return List.copyOf(lines);
        }
    }
}
