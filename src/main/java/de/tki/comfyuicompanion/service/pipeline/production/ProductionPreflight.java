package de.tki.comfyuicompanion.service.pipeline.production;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Honest local estimate shown before ComfyUI generation starts.
 */
public final class ProductionPreflight {

    private ProductionPreflight() {
    }

    public static PreflightPlan plan(ProductionPipelinePreset preset,
                                     int sceneCount,
                                     double plannedSeconds,
                                     int width,
                                     int height,
                                     ModelRoutingAdvisor.RoutingDecision routing,
                                     boolean ffmpeg,
                                     boolean ffmpegMissing,
                                     boolean ffprobe,
                                     boolean tts,
                                     boolean comfyOnline,
                                     String referenceNote) {
        ProductionPipelinePreset active = preset == null ? ProductionPipelinePreset.CINEMATIC : preset;
        int scenes = Math.max(1, sceneCount);
        double seconds = plannedSeconds > 0 ? plannedSeconds : active.plannedDurationSeconds(scenes);
        ModelRoutingAdvisor.RoutingDecision decision = routing;
        List<String> warnings = new ArrayList<>();
        List<String> blockers = new ArrayList<>();

        if (ffmpegMissing) {
            blockers.add("FFmpeg is not available. Stitching stays blocked until it is installed or the path is set.");
        } else if (!ffmpeg) {
            warnings.add("FFmpeg did not answer in time. Stitching will still try the configured path.");
        }
        if (!ffprobe) {
            warnings.add("ffprobe is not available. Stream, duration, and codec checks will be skipped.");
        }
        if (!tts && active.expectsNarration()) {
            warnings.add("Local narration is not available. Spoken lines fall back to silent clips.");
        }
        if (!comfyOnline && !"image-fallback".equals(decision.modelId())) {
            warnings.add("ComfyUI is offline. The run will try to start it before generating clips.");
        }
        if (decision.vramAssumed()) {
            warnings.add("VRAM was not measured. Routing assumes 12 GB and keeps that estimate visible.");
        }
        if (decision.usedFallback()) {
            warnings.add(decision.reason());
        }

        int assets = scenes;
        if (active.expectsNarration()) {
            assets += scenes;
        }
        if (active.musicMix() >= 0.20) {
            assets += scenes;
        }
        assets += 1;
        if (active.subtitlesExpected()) {
            assets += 1;
        }
        double minutes = decision.minutesPerScene() * scenes + 1.0;

        List<String> lines = new ArrayList<>();
        lines.add(active.label() + " — " + active.summary() + " " + active.mixLine() + ".");
        lines.add(String.format(Locale.US, "Plan: %d scenes, about %.0f s, %d×%d.", scenes, seconds, width, height));
        lines.add("Model: " + decision.displayName() + ". " + decision.reason());
        if (decision.fallbackDisplayName() != null && !decision.fallbackDisplayName().isBlank()) {
            lines.add("Fallback: " + decision.fallbackDisplayName() + ".");
        }
        lines.add(String.format(Locale.US,
                "Estimate: about %.0f GB VRAM, %.0f min, %d assets. This is a local estimate, not a bill.",
                decision.estimatedVramGb(), minutes, assets));
        if (referenceNote != null && !referenceNote.isBlank()) {
            lines.add(referenceNote);
        }
        lines.addAll(blockers);
        lines.addAll(warnings);
        return new PreflightPlan(active, scenes, seconds, assets, minutes, decision, List.copyOf(warnings),
                List.copyOf(blockers), List.copyOf(lines));
    }

    /**
     * @param preset production shape
     * @param sceneCount scenes in the plan
     * @param durationSeconds planned master length
     * @param assetCount clips, narration, music beds, master, and cue sheet
     * @param minutes rough wall-clock estimate
     * @param routing chosen recipe and the reason
     * @param warnings non-blocking notes
     * @param blockers problems that stop the FFmpeg compose
     * @param lines text shown in the console and the review drawer
     */
    public record PreflightPlan(ProductionPipelinePreset preset,
                                int sceneCount,
                                double durationSeconds,
                                int assetCount,
                                double minutes,
                                ModelRoutingAdvisor.RoutingDecision routing,
                                List<String> warnings,
                                List<String> blockers,
                                List<String> lines) {
        public boolean composeBlocked() {
            return !blockers.isEmpty();
        }

        public String oneLine() {
            String base = String.format(Locale.US, "%s · %d scenes · ~%.0fs · %s · ~%.0f min · ~%.0f GB",
                    preset.label(), sceneCount, durationSeconds, routing.shortName(), minutes, routing.estimatedVramGb());
            if (!blockers.isEmpty()) {
                return base + " · blocked";
            }
            if (!warnings.isEmpty()) {
                return base + " · " + warnings.size() + (warnings.size() == 1 ? " note" : " notes");
            }
            return base;
        }
    }
}
