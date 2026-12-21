package de.tki.comfyuicompanion.service.pipeline.production;

import de.tki.comfyuicompanion.domain.Scene;

import java.util.List;
import java.util.Locale;

/**
 * A production shape for Video Architect: pacing, mix, and scene roles.
 * The four presets configure defaults. Sampling stays under Fine tune.
 */
public enum ProductionPipelinePreset {

    CINEMATIC(
            "Cinematic",
            "Trailer pacing with a short hook, a motion-led body, and a held close.",
            5, 5.0, 0.18, 0.20, 0.45, 0.40, true, true, "crossfade", 0.40,
            new String[]{"Hook", "Escalation", "Turn", "Spectacle", "Button"}),
    ANIMATED_EXPLAINER(
            "Animated explainer",
            "One idea per scene. Narration leads and music stays under the voice.",
            6, 4.0, 0.12, 0.16, 0.82, 0.18, true, false, "fade", 0.35,
            new String[]{"Question", "Mechanism", "Example", "Step", "Misconception", "Recap"}),
    DOCUMENTARY_MONTAGE(
            "Documentary montage",
            "Short observational cuts. Music leads and narration stays optional.",
            8, 3.0, 0.10, 0.12, 0.12, 0.75, false, true, "cut", 0.0,
            new String[]{"Establish", "Detail", "Contrast", "Texture", "Turn", "Resolve", "Echo", "Hold"}),
    PRODUCT_TEASER(
            "Product teaser",
            "Fast product beats: problem, product, proof, and a call to action.",
            4, 2.5, 0.25, 0.25, 0.35, 0.55, true, true, "crossfade", 0.25,
            new String[]{"Problem", "Product", "Proof", "Call to action"});

    /** Timeline frame rate shared with the FFmpeg subtitle pass. */
    public static final double TIMELINE_FPS = 30.0;

    private final String label;
    private final String summary;
    private final int targetScenes;
    private final double secondsPerScene;
    private final double hookShare;
    private final double closeShare;
    private final double narrationMix;
    private final double musicMix;
    private final boolean subtitlesExpected;
    private final boolean motionLed;
    private final String transition;
    private final double transitionSeconds;
    private final String[] sceneRoles;

    ProductionPipelinePreset(String label, String summary, int targetScenes, double secondsPerScene,
                             double hookShare, double closeShare, double narrationMix, double musicMix,
                             boolean subtitlesExpected, boolean motionLed, String transition,
                             double transitionSeconds, String[] sceneRoles) {
        this.label = label;
        this.summary = summary;
        this.targetScenes = targetScenes;
        this.secondsPerScene = secondsPerScene;
        this.hookShare = hookShare;
        this.closeShare = closeShare;
        this.narrationMix = narrationMix;
        this.musicMix = musicMix;
        this.subtitlesExpected = subtitlesExpected;
        this.motionLed = motionLed;
        this.transition = transition;
        this.transitionSeconds = transitionSeconds;
        this.sceneRoles = sceneRoles.clone();
    }

    public String label() {
        return label;
    }

    public String summary() {
        return summary;
    }

    public int targetScenes() {
        return targetScenes;
    }

    public double secondsPerScene() {
        return secondsPerScene;
    }

    public double hookShare() {
        return hookShare;
    }

    public double closeShare() {
        return closeShare;
    }

    public double narrationMix() {
        return narrationMix;
    }

    public double musicMix() {
        return musicMix;
    }

    public boolean subtitlesExpected() {
        return subtitlesExpected;
    }

    public boolean motionLed() {
        return motionLed;
    }

    public String transition() {
        return transition;
    }

    public boolean expectsNarration() {
        return narrationMix >= 0.30;
    }

    public boolean expectsAudibleBed() {
        return musicMix >= 0.25 || narrationMix >= 0.30;
    }

    public String roleAt(int index) {
        if (sceneRoles.length == 0) {
            return "Scene";
        }
        return sceneRoles[Math.min(Math.max(index, 0), sceneRoles.length - 1)];
    }

    /**
     * @return a scene count blended from the preset target and the idea's sentences
     */
    public int suggestSceneCount(String idea) {
        if (idea == null || idea.isBlank()) {
            return targetScenes;
        }
        int meaningful = 0;
        for (String sentence : idea.split("[.!?]+")) {
            if (sentence.trim().length() > 8) {
                meaningful++;
            }
        }
        if (meaningful <= 1) {
            return targetScenes;
        }
        int blended = (int) Math.round((targetScenes + meaningful) / 2.0);
        return Math.max(3, Math.min(8, blended));
    }

    public double plannedDurationSeconds(int sceneCount) {
        return Math.max(1, sceneCount) * secondsPerScene;
    }

    /**
     * @return hook, body, and close durations that add up to {@code totalSeconds}
     */
    public List<Beat> beats(double totalSeconds) {
        double total = Math.max(1.0, totalSeconds);
        double hook = total * hookShare;
        double close = total * closeShare;
        double body = Math.max(0.4, total - hook - close);
        return List.of(
                new Beat(BeatRole.HOOK, hook, "Open on the strongest image."),
                new Beat(BeatRole.BODY, body, "Carry the idea with distinct shots."),
                new Beat(BeatRole.CLOSE, close, "Land the last line and hold it."));
    }

    /**
     * Writes preset timing onto scenes that do not already have a chosen transition.
     *
     * @param scenes timeline scenes in order
     * @param sceneSeconds length of each scene; the preset length is used when a slot is missing
     */
    public void applyTiming(List<Scene> scenes, List<Double> sceneSeconds) {
        if (scenes == null || scenes.isEmpty()) {
            return;
        }
        int cursor = 0;
        for (int i = 0; i < scenes.size(); i++) {
            Scene scene = scenes.get(i);
            double seconds = sceneSeconds != null && i < sceneSeconds.size()
                    ? sceneSeconds.get(i)
                    : secondsPerScene;
            int frames = Math.max(8, (int) Math.round(Math.max(0.8, seconds) * TIMELINE_FPS));
            scene.setStartFrame(cursor);
            scene.setEndFrame(cursor + frames);
            cursor += frames;
            String current = scene.getTransitionType();
            if (current == null || current.isBlank() || "none".equalsIgnoreCase(current)) {
                scene.setTransitionType(transition);
                scene.setTransitionDuration(transitionSeconds);
            }
        }
    }

    public String mixLine() {
        return String.format(Locale.US, "Narration %.0f%% · music %.0f%%", narrationMix * 100, musicMix * 100);
    }

    @Override
    public String toString() {
        return label;
    }

    public enum BeatRole {
        HOOK, BODY, CLOSE
    }

    /**
     * @param role structural role
     * @param seconds duration of that role
     * @param guidance short directing note
     */
    public record Beat(BeatRole role, double seconds, String guidance) {
    }
}
