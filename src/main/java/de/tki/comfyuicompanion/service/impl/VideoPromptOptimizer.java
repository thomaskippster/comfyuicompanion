package de.tki.comfyuicompanion.service.impl;

import de.tki.comfyuicompanion.service.IVideoPromptOptimizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Enterprise implementation of {@link IVideoPromptOptimizer}.
 * Guarantees that generated and edited video prompts contain explicit camera trajectories
 * and kinetic physics directives required by video diffusion models (Wan 2.1/2.2, Hunyuan, LTX).
 */
@Service
/**
 * Represents the video prompt optimizer class.
 */
public class VideoPromptOptimizer implements IVideoPromptOptimizer {

    private static final Logger logger = LoggerFactory.getLogger(VideoPromptOptimizer.class);

    // Regex pattern identifying active camera motion directives
    private static final Pattern CAMERA_MOTION_PATTERN = Pattern.compile(
            "(?i)\\b(camera (slowly |rapidly |smoothly )?(pushes|pulls|tracks|pans|tilts|glides|dollies|zooms|moves|sweeps|flies|swoops|orbits)|" +
                    "tracking shot|push-in|crane shot|drone (swoop|flyover|shot)|steadicam|handheld camera motion|orbiting shot|pan (left|right|up|down))\\b"
    );

    // Regex pattern identifying physical/kinetic action verbs (all tenses)
    private static final Pattern KINETIC_ACTION_PATTERN = Pattern.compile(
            "(?i)\\b(blow|blows|blowing|blew|walk|walks|walking|walked|run|runs|running|ran|stride|strides|striding|strode|move|moves|moving|moved|swirl|swirls|swirling|flow|flows|flowing|flowed|crash|crashes|crashing|crashed|surge|surges|surging|surged|flutter|flutters|fluttering|drift|drifts|drifting|drifted|fall|falls|falling|fell|rise|rises|rising|rose|swoop|swoops|swooping|speed|speeds|speeding|spin|spins|spinning|spun|whip|whips|whipping|whipped|dance|dances|dancing|glide|glides|gliding)\\b"
    );

    // Problematic static terms that prompt video diffusion models to freeze
    private static final List<ReplacementRule> STATIC_REPLACEMENTS = List.of(
            new ReplacementRule(Pattern.compile("(?i)\\bwide establishing shot\\b"), "wide cinematic tracking shot"),
            new ReplacementRule(Pattern.compile("(?i)\\bestablishing shot\\b"), "slow push-in tracking shot"),
            new ReplacementRule(Pattern.compile("(?i)\\bphoto of\\b"), "cinematic footage of"),
            new ReplacementRule(Pattern.compile("(?i)\\bphotograph of\\b"), "cinematic footage of"),
            new ReplacementRule(Pattern.compile("(?i)\\bstatic shot\\b"), "smooth cinematic camera glide"),
            new ReplacementRule(Pattern.compile("(?i)\\bfading (orange |golden |warm |dim )?light\\b"), "deep twilight backlight"),
            new ReplacementRule(Pattern.compile("(?i)\\bfading light\\b"), "deep twilight ambient lighting"),
            new ReplacementRule(Pattern.compile("(?i)\\bdust motes dance in the air\\b"), "wind whips swirling dust across the scene")
    );

    private record ReplacementRule(Pattern pattern, String replacement) {}

    @Override
    public String buildStoryboardSystemPrompt() {
        return buildStoryboardSystemPrompt(null, 0, 0, 5);
    }

    @Override
    public String buildStoryboardSystemPrompt(String targetModel, int width, int height, int sceneCount) {
        int count = sceneCount > 0 ? sceneCount : 5;
        boolean isQwen = targetModel != null && targetModel.toLowerCase().contains("qwen");
        String modelDirective = (targetModel != null && !targetModel.isBlank())
                ? "Target Video Diffusion Architecture: " + targetModel + ".\n"
                : "";
        String resolutionDirective = (width > 0 && height > 0)
                ? String.format("Target Resolution & Aspect Ratio: %dx%d.\n", width, height)
                : "";
        String modelSpecificNote = isQwen
                ? "Ensure strictly valid JSON matching Qwen ChatML schema without any explanatory prefix or markdown code fence."
                : "Return strictly valid JSON only without markdown code fences.";

        return String.format("""
                You are an award-winning cinematographer and prompt architect for local video models, especially Wan 2.2 5B (FastWan) on a 16 GB GPU. Write short motion-first English visual prompts (one hero subject, explicit camera move, concrete lighting). Your task is to transform the user's idea into a visually stunning, temporally consistent storyboard in strict JSON format.
                %s%s%s

                STRICT RULES FOR EVERY SCENE:
                1. SEPARATE NARRATION FROM VISUALS:
                   - "narration": Short, atmospheric voiceover/subtitle sentence (max 12 words, in the language of the user's prompt).
                   - "visual_prompt": STRICTLY in English. Describe ONLY what a physical camera lens can see.
                   - "sfx_prompt": English descriptive ambient sound effect and atmospheric audio cues (e.g., "Deafening rocket thruster ignition, explosive low-end bass rumble, atmospheric launch sfx").
                2. NO ABSTRACT METAPHORS IN VISUAL_PROMPT:
                   - NEVER use poetic phrases like "shattered silence", "collective breath", "inevitable", or "primal scream" in "visual_prompt".
                   - Translate emotions into concrete physical visuals (e.g., instead of "tension in the air", write "extreme close-up of a weathered astronaut helmet visor reflecting a bright rocket ignition, crisp rim lighting").
                3. NO UNDEFINED CROWDS OR BLOBS:
                   - NEVER generate vague crowds in fog or darkness. Always focus on 1 clearly defined hero subject per shot with distinct foreground, midground, and background depth.
                4. MANDATORY VISUAL PROMPT FORMULA:
                   Structure every "visual_prompt" exactly in this order:
                   [Camera Shot & Angle] + [Concrete Hero Subject with specific textures] + [Environment & Depth] + [Lighting & Atmosphere] + [Technical Camera Specs].
                5. GLOBAL STYLE ANCHOR FOR TEMPORAL CONSISTENCY:
                   - Define a single "style_anchor" (lens, film stock, color grading, lighting style) that keeps all scenes visually unified without locking pixel coordinates.
                6. HERO SUBJECT LOCK:
                   - Define one "hero_subject": the exact identity, colors, materials, and distinctive details of the main subject.
                   - Every "visual_prompt" must show that same hero subject. Camera angle may change. Identity, paint color, body shape, wardrobe, and materials must not.
                   - Keep the same time of day, weather, and color grade in every scene unless the user explicitly asks for a time jump.
                7. GLOBAL NEGATIVE PROMPT:
                   - Provide a strong "negative_prompt": "blurry, out of focus, abstract blobs, faceless crowd, muddy colors, color banding, overexposed vertical streaks, ghosting, morphing, low resolution, deformed, watermark, text, different vehicle, identity change, style change".

                REQUIRED SCENE COUNT: Exactly %d sequential scenes.

                OUTPUT STRICTLY VALID JSON ONLY (NO MARKDOWN BLOCKS, NO EXPLANATIONS):
                {
                  "project_title": "String",
                  "style_anchor": "35mm anamorphic lens, f/2.8, cinematic color grading, volumetric lighting, razor-sharp focus, intricate surface textures, 8k photorealistic",
                  "hero_subject": "the same hero subject in every shot, identical colors, materials, and identity",
                  "negative_prompt": "blurry, out of focus, abstract blobs, faceless crowd, muddy colors, color banding, overexposed streaks, ghosting, low resolution, text, watermark, different vehicle, identity change, style change",
                  "scenes": [
                    {
                      "scene_id": 1,
                      "duration_seconds": 4,
                      "camera_motion": "slow_push_in | slow_pan_right | slow_pan_left | static_focus | crane_up",
                      "narration": "String",
                      "visual_prompt": "String",
                      "sfx_prompt": "Deafening rocket engine ignition roar, explosive low-end bass rumble"
                    }
                  ]
                }
                """, modelDirective, resolutionDirective, modelSpecificNote, count).strip();
    }

    @Override
    public String optimizeVideoPrompt(String rawPrompt) {
        if (rawPrompt == null || rawPrompt.trim().isEmpty()) {
            return "Camera slowly pushes forward, cinematic scene with dynamic motion.";
        }

        String cleaned = rawPrompt.trim();

        // 1. Sanitize static photography keywords
        for (ReplacementRule rule : STATIC_REPLACEMENTS) {
            cleaned = rule.pattern().matcher(cleaned).replaceAll(rule.replacement());
        }

        // 2. Ensure active camera motion is present at the beginning or within the prompt
        boolean hasCamera = CAMERA_MOTION_PATTERN.matcher(cleaned).find();
        if (!hasCamera) {
            // Select appropriate camera motion based on content hints
            String cameraPrefix;
            String lower = cleaned.toLowerCase();
            if (lower.contains("landscape") || lower.contains("desert") || lower.contains("mountain") || lower.contains("sky") || lower.contains("sea")) {
                cameraPrefix = "Camera slowly pushes forward over ";
            } else if (lower.contains("portrait") || lower.contains("face") || lower.contains("character") || lower.contains("person") || lower.contains("man") || lower.contains("woman")) {
                cameraPrefix = "Smooth tracking camera moves slowly past ";
            } else {
                cameraPrefix = "Cinematic camera glides forward through ";
            }

            // Lowercase first letter if prepending cleanly
            if (cleaned.length() > 0 && Character.isUpperCase(cleaned.charAt(0))) {
                cleaned = cameraPrefix + Character.toLowerCase(cleaned.charAt(0)) + cleaned.substring(1);
            } else {
                cleaned = cameraPrefix + cleaned;
            }
        }

        // 3. Ensure environmental dynamics or kinetic verbs exist without rewriting weather or interiors
        boolean hasAction = KINETIC_ACTION_PATTERN.matcher(cleaned).find();
        if (!hasAction) {
            cleaned = cleaned + ", " + kineticFallback(cleaned);
        }

        return cleaned;
    }

    @Override
    public String enrichFallbackPrompt(String sentence) {
        if (sentence == null || sentence.trim().isEmpty()) {
            return "Camera slowly pushes forward, cinematic scene with dynamic atmospheric movement.";
        }

        String trimmed = sentence.trim();
        // Remove trailing punctuation for smooth sentence chaining
        trimmed = trimmed.replaceAll("[.!?]+$", "");

        String base = "Camera slowly pushes forward, cinematic view of " + trimmed +
                ", " + kineticFallback(trimmed) + ", dynamic cinematic lighting, photorealistic textures";

        return optimizeVideoPrompt(base);
    }

    @Override
    public boolean hasMotionDirectives(String prompt) {
        if (prompt == null || prompt.isBlank()) return false;
        boolean hasCamera = CAMERA_MOTION_PATTERN.matcher(prompt).find();
        boolean hasAction = KINETIC_ACTION_PATTERN.matcher(prompt).find();
        return hasCamera || hasAction;
    }

    private static final String CONTINUITY_NEGATIVE =
            "different vehicle, different car model, color change, identity change, costume change, style change, "
                    + "illustration, painting, anime, cartoon, inconsistent lighting, weather change";

    private enum LightingGroup {
        RAIN("rain", java.util.List.of("summer rain", "heavy rain", "rain-soaked", "rain soaked", "wet asphalt", "rainy night", "rainy", "raining", "rain")),
        NIGHT("night", java.util.List.of("pitch-black night", "pitch black night", "night silhouette", "dark night sky", "midnight sky", "deep night", "nighttime", "night")),
        DUSK_DAWN("dusk", java.util.List.of("purple-hued dusk", "purple dusk", "dusk twilight", "dusk", "twilight", "dawn", "sunrise")),
        GOLDEN_HOUR("golden hour", java.util.List.of("golden hour sunset", "golden hour", "sunset backlight", "during sunset", "sunset")),
        DAYLIGHT("daylight", java.util.List.of("bright midday", "noon sun", "harsh noon sunlight", "bright midday sun", "clear daylight", "harsh sunlight", "sunlight", "sunny", "daylight"));

        private final String label;
        private final java.util.List<String> keywords;

        LightingGroup(String label, java.util.List<String> keywords) {
            this.label = label;
            this.keywords = keywords;
        }

        public static LightingGroup find(String prompt) {
            if (prompt == null || prompt.isBlank()) return null;
            String lower = prompt.toLowerCase();
            for (LightingGroup g : values()) {
                for (String kw : g.keywords) {
                    if (java.util.regex.Pattern.compile("\\b" + java.util.regex.Pattern.quote(kw) + "\\b").matcher(lower).find()) {
                        return g;
                    }
                }
            }
            return null;
        }

        public static LightingGroup findConflict(String prompt, LightingGroup master) {
            if (prompt == null || prompt.isBlank() || master == null) {
                return null;
            }
            String lower = prompt.toLowerCase();
            for (LightingGroup g : values()) {
                if (g == master) {
                    continue;
                }
                for (String kw : g.keywords) {
                    if (java.util.regex.Pattern.compile("\\b" + java.util.regex.Pattern.quote(kw) + "\\b").matcher(lower).find()) {
                        return g;
                    }
                }
            }
            return null;
        }

        /**
         * Handles the strip from operation.
         * @param prompt the prompt
         * @return the String result
         */
        public String stripFrom(String prompt) {
            String res = prompt;
            for (String kw : keywords) {
                res = res.replaceAll("(?i)\\b" + java.util.regex.Pattern.quote(kw) + "\\b", "");
            }
            return res.replaceAll("\\s{2,}", " ").trim();
        }
    }

    @Override
    public void harmonizeSceneLighting(java.util.List<de.tki.comfyuicompanion.domain.Scene> scenes) {
        if (scenes == null || scenes.size() <= 1) {
            return;
        }

        // 1. Detect Scene 1's lighting group
        String scene1Prompt = scenes.get(0).getPrompt();
        LightingGroup masterGroup = LightingGroup.find(scene1Prompt);
        if (masterGroup == null) {
            return; // No explicit lighting group established in Scene 1
        }

        String masterAnchor = extractLightingAnchor(scene1Prompt, masterGroup);

        // 2. Harmonize subsequent scenes ONLY if they contradict Scene 1's lighting group
        for (int i = 1; i < scenes.size(); i++) {
            de.tki.comfyuicompanion.domain.Scene sc = scenes.get(i);
            String prompt = sc.getPrompt();
            if (prompt == null || prompt.isBlank()) continue;

            LightingGroup sceneGroup = LightingGroup.find(prompt);
            LightingGroup conflict = LightingGroup.findConflict(prompt, masterGroup);
            if (conflict != null) {
                String harmonized = conflict.stripFrom(prompt);
                if (harmonized.endsWith(".")) {
                    harmonized = harmonized.substring(0, harmonized.length() - 1).trim();
                }
                if (LightingGroup.find(harmonized) != masterGroup) {
                    harmonized = harmonized + ", " + masterAnchor + ".";
                }
                sc.setPrompt(harmonized);
            } else if (sceneGroup == null) {
                String harmonized = prompt.trim();
                if (harmonized.endsWith(".")) {
                    harmonized = harmonized.substring(0, harmonized.length() - 1).trim();
                }
                sc.setPrompt(harmonized + ", " + masterAnchor + ".");
            }
        }
    }

    @Override
    public void lockStoryboardContinuity(java.util.List<de.tki.comfyuicompanion.domain.Scene> scenes) {
        if (scenes == null || scenes.isEmpty()) {
            return;
        }
        harmonizeSceneLighting(scenes);
        de.tki.comfyuicompanion.domain.Scene first = scenes.get(0);
        String styleAnchor = first.getStyleAnchor();
        for (de.tki.comfyuicompanion.domain.Scene scene : scenes) {
            if (scene == null) {
                continue;
            }
            String prompt = scene.getPrompt() != null ? scene.getPrompt().trim() : "";
            if (!prompt.toLowerCase(java.util.Locale.ROOT).contains("same hero subject")) {
                prompt = appendClause(prompt, "same hero subject identity, colors, materials, and wardrobe as the previous shot, "
                        + "photoreal cinematic footage, consistent color grading");
            }
            if (styleAnchor != null && !styleAnchor.isBlank() && !prompt.contains(styleAnchor.trim())) {
                prompt = appendClause(prompt, styleAnchor.trim());
            }
            scene.setPrompt(prompt);
            String negative = scene.getNegativePrompt();
            if (negative == null || negative.isBlank()) {
                scene.setNegativePrompt(CONTINUITY_NEGATIVE);
            } else if (!negative.toLowerCase(java.util.Locale.ROOT).contains("identity change")) {
                scene.setNegativePrompt(negative.trim() + ", " + CONTINUITY_NEGATIVE);
            }
        }
    }

    private static String appendClause(String prompt, String clause) {
        if (prompt == null || prompt.isBlank()) {
            return clause;
        }
        String trimmed = prompt.trim().replaceAll("[,.]+$", "");
        return trimmed + ", " + clause;
    }

    static String kineticFallback(String prompt) {
        String lower = prompt == null ? "" : prompt.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("interior") || lower.contains("dashboard") || lower.contains("cabin")
                || lower.contains("cockpit") || lower.contains("close-up") || lower.contains("closeup")
                || lower.contains("close up") || lower.contains("wheel") || lower.contains("grille")
                || lower.contains("indoor") || lower.contains("inside")) {
            return "subtle reflections shift across the surfaces with gentle camera motion";
        }
        if (java.util.regex.Pattern.compile("\\b(rain|rainy|wet|night)\\b").matcher(lower).find()) {
            return "rain streaks slide across reflective surfaces with atmospheric movement";
        }
        return "fast-moving clouds drift in the background with windswept atmospheric movement";
    }

    private String extractLightingAnchor(String prompt, LightingGroup group) {
        if (prompt == null || prompt.isBlank() || group == null) {
            return "cinematic atmospheric lighting";
        }
        String lower = prompt.toLowerCase();
        for (String kw : group.keywords) {
            int idx = lower.indexOf(kw);
            if (idx >= 0) {
                int endIdx = prompt.indexOf('.', idx);
                if (endIdx > idx) {
                    return prompt.substring(idx, endIdx).trim();
                }
                return kw + " lighting, atmospheric haze";
            }
        }
        return group.label + " lighting, atmospheric haze";
    }

    @Override
    public String inferSfxPrompt(String visualPrompt, String narration) {
        String combined = ((visualPrompt != null ? visualPrompt : "") + " " + (narration != null ? narration : "")).toLowerCase(java.util.Locale.ROOT);
        if (combined.contains("rocket") || combined.contains("ignition") || combined.contains("thruster")
                || combined.contains("launch") || combined.contains("liftoff")) {
            return "Deafening rocket thruster ignition roar, explosive low-end bass rumble, atmospheric launch sfx";
        }
        if (combined.contains("explosion") || combined.contains("blast") || combined.contains("fire") || combined.contains("flame")) {
            return "Crackling roaring flames, explosive detonation blast, cinematic bass rumble";
        }
        if (combined.contains("space") || combined.contains("astronaut") || combined.contains("visor") || combined.contains("helmet")) {
            return "Hollow astronaut suit breathing, radio telemetry beep, deep cosmic atmospheric drone";
        }
        if (combined.contains("rain") || combined.contains("storm") || combined.contains("thunder") || combined.contains("lightning")) {
            return "Heavy rain pouring, rolling thunder rumble, atmospheric stormy wind gust";
        }
        if (combined.contains("ocean") || combined.contains("sea") || combined.contains("wave") || combined.contains("beach")) {
            return "Crashing ocean surf, foaming sea waves, deep marine coastal ambience";
        }
        if (combined.contains("car") || combined.contains("engine") || combined.contains("drive") || combined.contains("speed")) {
            return "Revving high-performance engine, tires rushing against pavement, wind rush";
        }
        if (combined.contains("city") || combined.contains("street") || combined.contains("crowd") || combined.contains("traffic")) {
            return "Urban street ambience, distant traffic rumble, atmospheric city echo";
        }
        return "Cinematic sub-bass atmospheric soundscape, ambient cinematic drone";
    }
}
