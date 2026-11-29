package de.tki.comfyuicompanion.service.pipeline.quality;

import de.tki.comfyuicompanion.domain.Scene;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Rule-based storyboard used when a local LLM is not available.
 * The stock rocket-launch prompt is expanded into distinct camera shots instead of one generic wrap per sentence.
 */
public final class CinematicStoryboardDeconstructor {

    public static final String STYLE = "35mm anamorphic lens, daylight color, volumetric dust, razor-sharp metal and concrete texture, photoreal";
    public static final String NEGATIVE = "static frame, frozen pose, morphing geometry, extra limbs, faceless blob crowd, "
            + "watermark, text, logo, blurry, flicker, overexposed vertical streaks";

    private CinematicStoryboardDeconstructor() {
    }

    /**
     * @param idea raw story text
     * @param width delivery width stored on the scene (the base stage still renders lower)
     * @param height delivery height stored on the scene
     * @return crafted scenes, or an empty list when the idea is not a known set piece
     */
    public static List<Scene> tryDeconstruct(String idea, int width, int height) {
        if (idea == null || idea.isBlank()) {
            return List.of();
        }
        String lower = idea.toLowerCase(Locale.ROOT);
        boolean rocket = lower.contains("rocket");
        boolean launch = lower.contains("launch") || lower.contains("pad") || lower.contains("desert");
        if (!(rocket && launch)) {
            return List.of();
        }
        boolean spectators = lower.contains("train") || lower.contains("station") || lower.contains("people") || lower.contains("watch");
        List<Shot> shots = new ArrayList<>();
        shots.add(new Shot(
                "Wide desert pad",
                "Slow push-in from a low angle across cracked desert concrete toward a white orbital rocket standing on the launch pad, "
                        + "heat haze rising, service towers and a few technicians in orange suits walking, hard sunlight and long shadows",
                "Heat haze and distant wind over the pad",
                "slow_push_in"));
        shots.add(new Shot(
                "Ignition",
                "The rocket engines ignite, orange flame and a shock of dust blast outward across the pad, "
                        + "camera cranes upward through the smoke, sparks streak, harsh orange key light against blue sky",
                "Deafening engine ignition and a low bass rumble",
                "crane_up"));
        shots.add(new Shot(
                "Liftoff",
                "The rocket lifts off and climbs, camera tilts up and tracks the rising body, shock diamonds in the exhaust, "
                        + "the tower falls away, clouds of dust roll across the desert",
                "Sustained rocket roar fading with altitude",
                "tilt_up_tracking"));
        if (spectators) {
            shots.add(new Shot(
                    "Train station",
                    "On an open-air desert train platform, three travelers in worn coats stop and look up, "
                            + "camera slowly pans from their faces to the rocket trail crossing a clear sky, "
                            + "a stationary train car sits in the midground, crisp daylight",
                    "Wind on the platform and a distant rocket rumble",
                    "slow_pan_up"));
        }
        List<Scene> scenes = new ArrayList<>();
        for (int i = 0; i < shots.size(); i++) {
            Shot shot = shots.get(i);
            Scene scene = new Scene();
            scene.setSceneId("S" + (i + 1));
            scene.setPrompt(shot.visual() + ", " + STYLE);
            scene.setNarrationText(shot.title());
            scene.setSfxPrompt(shot.sfx());
            scene.setCameraMotion(shot.camera());
            scene.setStyleAnchor(STYLE);
            scene.setNegativePrompt(NEGATIVE);
            scene.setWidth(width > 0 ? width : 1280);
            scene.setHeight(height > 0 ? height : 720);
            scene.setCfgScale(1.0);
            scene.setSteps(8);
            scene.setSeed(VideoQualitySettings.standard16Gb().masterSeed() + i);
            scene.setStartFrame(0);
            scene.setEndFrame(5 * 16);
            scenes.add(scene);
        }
        return List.copyOf(scenes);
    }

    private record Shot(String title, String visual, String sfx, String camera) {
    }
}
