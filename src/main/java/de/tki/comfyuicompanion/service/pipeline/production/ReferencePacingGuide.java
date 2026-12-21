package de.tki.comfyuicompanion.service.pipeline.production;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Builds scene lengths from a preset, optionally stretched to a local reference clip.
 * The guide keeps the reference duration and the hook/body/close split.
 * The subject stays the current idea.
 */
public final class ReferencePacingGuide {

    private ReferencePacingGuide() {
    }

    public static PacingPlan guide(ProductionPipelinePreset preset, int sceneCount, Double referenceDurationSeconds) {
        ProductionPipelinePreset active = preset == null ? ProductionPipelinePreset.CINEMATIC : preset;
        int count = Math.max(1, sceneCount);
        double natural = active.plannedDurationSeconds(count);
        boolean fromReference = referenceDurationSeconds != null && referenceDurationSeconds > 1.0;
        double total = fromReference
                ? Math.max(4.0, Math.min(180.0, referenceDurationSeconds))
                : natural;
        List<Double> sceneSeconds = new ArrayList<>();
        if (count == 1) {
            sceneSeconds.add(total);
        } else if (count == 2) {
            sceneSeconds.add(total * active.hookShare() / Math.max(0.2, active.hookShare() + active.closeShare()));
            sceneSeconds.add(total - sceneSeconds.get(0));
        } else {
            double hook = Math.max(0.8, total * active.hookShare());
            double close = Math.max(0.8, total * active.closeShare());
            if (hook + close > total - 0.8) {
                double scale = (total - 0.8) / (hook + close);
                hook *= scale;
                close *= scale;
            }
            double body = Math.max(0.8, total - hook - close);
            int bodyScenes = count - 2;
            sceneSeconds.add(hook);
            for (int i = 0; i < bodyScenes; i++) {
                sceneSeconds.add(body / bodyScenes);
            }
            sceneSeconds.add(close);
        }
        String keeps = fromReference
                ? String.format(Locale.US, "Keeps the reference length of %.0f s and the %s hook/body/close split.",
                total, active.label())
                : String.format(Locale.US, "Keeps the %s pace of %.1f s per scene.", active.label(), active.secondsPerScene());
        String changes = fromReference
                ? "Changes the subject, visuals, and narration to the current idea."
                : "No reference clip was provided, so the structure comes from the preset only.";
        return new PacingPlan(total, active.beats(total), List.copyOf(sceneSeconds), keeps, changes, fromReference);
    }

    /**
     * @param totalSeconds planned master length
     * @param beats hook, body, and close
     * @param sceneSeconds per-scene lengths matching the scene count
     * @param keeps what the structure preserves
     * @param changes what the structure replaces
     * @param fromReference true when a clip duration was used
     */
    public record PacingPlan(double totalSeconds, List<ProductionPipelinePreset.Beat> beats,
                             List<Double> sceneSeconds, String keeps, String changes, boolean fromReference) {
        public String note() {
            return keeps + " " + changes;
        }
    }
}
