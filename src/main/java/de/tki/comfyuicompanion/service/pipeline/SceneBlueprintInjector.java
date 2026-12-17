package de.tki.comfyuicompanion.service.pipeline;

import de.tki.comfyuicompanion.domain.MachineRenderPlan;
import de.tki.comfyuicompanion.domain.Scene;
import de.tki.comfyuicompanion.service.IHardwareProfileService;
import de.tki.comfyuicompanion.service.PromptBlueprintApiService;
import de.tki.comfyuicompanion.service.render.FrameBudget;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Component responsible for loading blueprint workflows and injecting parameters,
 * prompts, narration audio, and speaker reference images into workflow graph nodes.
 */
@Component
public class SceneBlueprintInjector {
    private static final Logger logger = LoggerFactory.getLogger(SceneBlueprintInjector.class);

    private final WorkflowTransformationService workflowTransformationService;
    private final de.tki.comfyuicompanion.service.impl.ComfyPngMetadataReader pngMetadataReader;
    private final IHardwareProfileService hardwareProfileService;

    public SceneBlueprintInjector() {
        this(null, null, null);
    }

    public SceneBlueprintInjector(WorkflowTransformationService workflowTransformationService) {
        this(workflowTransformationService, null, null);
    }

    public SceneBlueprintInjector(
            WorkflowTransformationService workflowTransformationService,
            de.tki.comfyuicompanion.service.impl.ComfyPngMetadataReader pngMetadataReader) {
        this(workflowTransformationService, pngMetadataReader, null);
    }

    /**
     * @param workflowTransformationService workflow graph transformer
     * @param pngMetadataReader             PNG metadata reader
     * @param hardwareProfileService        machine plan used to fit frames and sampling, optional
     */
    @Autowired
    public SceneBlueprintInjector(
            @Autowired(required = false) WorkflowTransformationService workflowTransformationService,
            @Autowired(required = false) de.tki.comfyuicompanion.service.impl.ComfyPngMetadataReader pngMetadataReader,
            @Autowired(required = false) IHardwareProfileService hardwareProfileService) {
        this.workflowTransformationService = workflowTransformationService != null
                ? workflowTransformationService
                : new WorkflowTransformationService(null);
        this.pngMetadataReader = pngMetadataReader != null
                ? pngMetadataReader
                : new de.tki.comfyuicompanion.service.impl.ComfyPngMetadataReader();
        this.hardwareProfileService = hardwareProfileService;
    }

    /**
     * Injects narration audio file reference into LoadAudio nodes in a workflow graph.
     *
     * @param workflowJson the workflow prompt JSON
     * @param filename the uploaded audio filename
     */
    public void injectAudio(JSONObject workflowJson, String filename) {
        JSONObject promptObj = workflowJson.has("prompt") ? workflowJson.getJSONObject("prompt") : workflowJson;
        boolean injected = false;
        for (String key : promptObj.keySet()) {
            JSONObject node = promptObj.optJSONObject(key);
            if (node == null) continue;
            String classType = node.optString("class_type", "");
            if ("LoadAudio".equals(classType) || "VHS_LoadAudio".equals(classType)) {
                JSONObject inputs = node.optJSONObject("inputs");
                if (inputs != null) {
                    inputs.put("audio", filename);
                    injected = true;
                    logger.info("🎵 [SceneBlueprintInjector] Injected audio '{}' into node ID: {}", filename, key);
                }
            }
        }
        if (!injected) {
            logger.info("ℹ️ [SceneBlueprintInjector] No LoadAudio/VHS_LoadAudio node found in workflow to inject audio.");
        }
    }

    /**
     * Injects speaker image reference into LoadImage nodes in a workflow graph.
     *
     * @param workflowJson the workflow prompt JSON
     * @param filename the uploaded speaker image filename
     */
    public void injectSpeakerImage(JSONObject workflowJson, String filename) {
        JSONObject promptObj = workflowJson.has("prompt") ? workflowJson.getJSONObject("prompt") : workflowJson;
        boolean injected = false;
        for (String key : promptObj.keySet()) {
            JSONObject node = promptObj.optJSONObject(key);
            if (node == null) continue;
            String classType = node.optString("class_type", "");
            if ("LoadImage".equals(classType)) {
                JSONObject inputs = node.optJSONObject("inputs");
                if (inputs != null) {
                    inputs.put("image", filename);
                    injected = true;
                    logger.info("📥 [SceneBlueprintInjector] Injected speaker image '{}' into LoadImage node ID: {}", filename, key);
                }
            }
        }
        if (!injected) {
            logger.info("ℹ️ [SceneBlueprintInjector] No LoadImage node found in workflow to inject speaker image.");
        }
    }

    /**
     * Injects textual prompt into text encoding nodes in a workflow graph.
     *
     * @param workflowJson the workflow prompt JSON
     * @param promptText the visual prompt description
     */
    public void injectPrompt(JSONObject workflowJson, String promptText) {
        JSONObject promptObj = workflowJson.has("prompt") ? workflowJson.getJSONObject("prompt") : workflowJson;
        boolean injected = false;

        for (String key : promptObj.keySet()) {
            JSONObject node = promptObj.optJSONObject(key);
            if (node == null) continue;

            String classType = node.optString("class_type", "");
            JSONObject inputs = node.optJSONObject("inputs");
            if (inputs == null) continue;

            if ("CLIPTextEncode".equals(classType)) {
                String text = inputs.optString("text", "");
                if (!text.toLowerCase().contains("blurry") && !text.toLowerCase().contains("bad hands")
                        && !text.toLowerCase().contains("worst quality") && !text.toLowerCase().contains("low quality")
                        && !text.toLowerCase().contains("静止") && !text.toLowerCase().contains("最差质量")) {
                    inputs.put("text", promptText);
                    injected = true;
                    logger.info("📥 [SceneBlueprintInjector] Injected visual_prompt into CLIPTextEncode node ID: {}", key);
                }
            } else if ("WanVideoTextEncode".equals(classType)) {
                inputs.put("positive_prompt", promptText);
                injected = true;
                logger.info("📥 [SceneBlueprintInjector] Injected visual_prompt into WanVideoTextEncode node ID: {}", key);
            } else if ("98ee9e5b-467b-40aa-a534-36033f27d0b4".equals(classType)
                    || "84e2cf3f-de93-40ef-ab22-b9375296917b".equals(classType)) {
                if (inputs.has("text")) {
                    inputs.put("text", promptText);
                } else {
                    inputs.put("value", promptText);
                }
                injected = true;
                logger.info("📥 [SceneBlueprintInjector] Injected visual_prompt into Video Gen Subgraph node ID: {}", key);
            } else if ("PrimitiveStringMultiline".equals(classType)) {
                inputs.put("value", promptText);
                injected = true;
                logger.info("📥 [SceneBlueprintInjector] Injected visual_prompt into PrimitiveStringMultiline node ID: {}", key);
            } else if (inputs.has("positive_prompt")) {
                inputs.put("positive_prompt", promptText);
                injected = true;
                logger.info("📥 [SceneBlueprintInjector] Injected visual_prompt into generic node '{}' ID: {}", classType, key);
            }
        }

        if (!injected) {
            throw new RuntimeException("Could not find suitable prompt input node in workflow template!");
        }
    }

    /**
     * Injects generation parameters (seeds, steps, cfg, duration) into a loaded blueprint workflow.
     *
     * @param workflowJson the blueprint workflow JSON
     * @param seed the random generation seed
     * @param filenamePrefix output filename prefix
     * @param scene the scene domain model
     */
    public void injectParamsIntoBlueprint(JSONObject workflowJson, long seed, String filenamePrefix, Scene scene) {
        JSONObject promptObj = workflowJson.has("prompt") ? workflowJson.getJSONObject("prompt") : workflowJson;
        double sceneDuration = (scene.getEndFrame() - scene.getStartFrame()) / 30.0;
        if (sceneDuration <= 0) {
            sceneDuration = 5.0;
        }
        MachineRenderPlan renderPlan = hardwareProfileService != null ? hardwareProfileService.getMachineRenderPlan() : null;
        FrameBudget.Fit frameFit = null;
        if (renderPlan != null) {
            frameFit = FrameBudget.fit(scene.getWidth(), scene.getHeight(), (float) sceneDuration,
                    renderPlan.framesPerSecond(), renderPlan);
            sceneDuration = frameFit.durationSeconds();
        }
        int samplingSteps = scene.getSteps() > 0 ? scene.getSteps() : (renderPlan != null ? renderPlan.videoSteps() : 20);
        double samplingCfg = scene.getCfgScale() > 0 ? scene.getCfgScale() : (renderPlan != null ? renderPlan.videoCfg() : 3.0);

        for (String key : promptObj.keySet()) {
            JSONObject node = promptObj.optJSONObject(key);
            if (node == null) continue;

            String classType = node.optString("class_type", "");
            JSONObject inputs = node.optJSONObject("inputs");
            if (inputs == null) continue;

            if ("84e2cf3f-de93-40ef-ab22-b9375296917b".equals(classType)
                    || "98ee9e5b-467b-40aa-a534-36033f27d0b4".equals(classType)) {
                if (inputs.has("value_1")) {
                    inputs.put("value_1", sceneDuration);
                    logger.info("📥 [SceneBlueprintInjector] Injected scene duration {}s into video subgraph node ID: {}", sceneDuration, key);
                }
            }

            long clampedSeed = PromptBlueprintApiService.clampSeedForNode(classType, seed);
            if (inputs.has("seed")) {
                inputs.put("seed", clampedSeed);
            }
            if (inputs.has("noise_seed")) {
                inputs.put("noise_seed", clampedSeed);
            }

            if ("KSampler".equals(classType) || "KSamplerAdvanced".equals(classType)) {
                if (inputs.has("steps")) {
                    inputs.put("steps", samplingSteps);
                }
                if (inputs.has("cfg")) {
                    inputs.put("cfg", samplingCfg);
                }
                if (inputs.has("denoise")) {
                    double d = inputs.optDouble("denoise", 1.0);
                    if (d < 0.88) {
                        inputs.put("denoise", 0.88);
                    }
                }
            } else if ("WanVideoSampler".equals(classType)) {
                int wanSteps = scene.getSteps() > 0 ? scene.getSteps() : samplingSteps;
                inputs.put("steps", wanSteps);
                double wanCfg = scene.getCfgScale() > 0 ? scene.getCfgScale() : samplingCfg;
                inputs.put("cfg", wanCfg);
                logger.info("📥 [SceneBlueprintInjector] Injected FastWan sampler parameters (steps: {}, cfg: {}) into node ID: {}", wanSteps, wanCfg, key);
            } else if ("WanVideoTextEncode".equals(classType)) {
                if (scene.getNegativePrompt() != null && !scene.getNegativePrompt().isBlank()) {
                    inputs.put("negative_prompt", scene.getNegativePrompt().trim());
                    logger.info("📥 [SceneBlueprintInjector] Injected negative prompt into WanVideoTextEncode node ID: {}", key);
                }
            } else if ("WanVideoEmptyEmbeds".equals(classType)) {
                if (frameFit != null) {
                    inputs.put("width", frameFit.width());
                    inputs.put("height", frameFit.height());
                    int frames = (int) Math.round(frameFit.durationSeconds() * frameFit.framesPerSecond());
                    if (frames > 0) inputs.put("num_frames", frames);
                } else {
                    if (scene.getWidth() > 0) inputs.put("width", scene.getWidth());
                    if (scene.getHeight() > 0) inputs.put("height", scene.getHeight());
                    int frames = (int) Math.round(sceneDuration * 16.0);
                    if (frames > 0) inputs.put("num_frames", frames);
                }
            }

            if ("CLIPTextEncode".equals(classType)) {
                String text = inputs.optString("text", "");
                boolean isNegative = text.toLowerCase().contains("blurry") || text.toLowerCase().contains("bad hands")
                        || text.toLowerCase().contains("worst quality") || text.toLowerCase().contains("low quality");
                if (isNegative && scene.getNegativePrompt() != null && !scene.getNegativePrompt().isBlank() && !text.contains(scene.getNegativePrompt().trim())) {
                    inputs.put("text", scene.getNegativePrompt().trim() + ", " + text);
                }
            }

            if ("VHS_VideoCombine".equals(classType) || "SaveVideo".equals(classType)) {
                inputs.put("filename_prefix", filenamePrefix);
                if ("VHS_VideoCombine".equals(classType)) {
                    inputs.put("save_output", true);
                }
            }
        }
        PromptBlueprintApiService.sanitizeAllSeedsInPrompt(promptObj);
    }

    /**
     * Loads and parses a blueprint workflow file from candidate directories.
     *
     * @param filename blueprint filename
     * @param comfyPath ComfyUI root directory
     * @return parsed JSONObject or null
     */
    public JSONObject loadBlueprintWorkflow(String filename, String comfyPath) {
        List<File> candidateDirs = buildCandidateDirs(comfyPath);

        for (File blueprintsDir : candidateDirs) {
            if (blueprintsDir == null || !blueprintsDir.exists() || !blueprintsDir.isDirectory()) {
                continue;
            }
            File blueprintFile = new File(blueprintsDir, filename);
            JSONObject parsed = parseBlueprintFile(blueprintFile);
            if (parsed != null) {
                return parsed;
            }
        }
        return null;
    }

    /**
     * Generic search discovering workflow blueprints matching keywords across candidate directories.
     *
     * @param comfyPath ComfyUI root directory
     * @param keywords keywords that must all be present in the filename (case-insensitive)
     * @return parsed blueprint JSON or null
     */
    public JSONObject findBlueprintByKeywords(String comfyPath, String... keywords) {
        if (keywords == null || keywords.length == 0) return null;
        List<File> candidateDirs = buildCandidateDirs(comfyPath);

        for (File dir : candidateDirs) {
            if (dir == null || !dir.exists() || !dir.isDirectory()) continue;
            File[] files = dir.listFiles((d, name) -> {
                String low = name.toLowerCase();
                if (!low.endsWith(".json") && !low.endsWith(".png")) return false;
                for (String kw : keywords) {
                    if (kw != null && !low.contains(kw.toLowerCase())) return false;
                }
                return true;
            });
            if (files != null && files.length > 0) {
                for (File f : files) {
                    JSONObject parsed = parseBlueprintFile(f);
                    if (parsed != null) {
                        logger.info("🔍 [SceneBlueprintInjector] Discovered matching workflow: {}", f.getAbsolutePath());
                        return parsed;
                    }
                }
            }
        }
        return null;
    }

    private List<File> buildCandidateDirs(String comfyPath) {
        List<File> candidateDirs = new ArrayList<>();
        if (comfyPath != null && !comfyPath.trim().isEmpty()) {
            candidateDirs.add(new File(comfyPath, "companion_blueprints"));
            candidateDirs.add(new File(comfyPath, "resources/ComfyUI/companion_blueprints"));
            candidateDirs.add(new File(comfyPath, "user/default/workflows/Wan2.2"));
            candidateDirs.add(new File(comfyPath, "user/default/workflows/FastWan 2.2 5B"));
            candidateDirs.add(new File(comfyPath, "user/default/workflows"));
            candidateDirs.add(new File(comfyPath, "models/workflows"));
        }
        candidateDirs.add(new File("companion_blueprints"));
        candidateDirs.add(new File(System.getProperty("user.dir"), "companion_blueprints"));
        return candidateDirs;
    }

    /**
     * Parses a blueprint file from JSON or PNG, handling format conversion if necessary.
     *
     * @param blueprintFile blueprint file
     * @return parsed JSON object or null
     */
    public JSONObject parseBlueprintFile(File blueprintFile) {
        if (!blueprintFile.exists() || !blueprintFile.isFile()) {
            return null;
        }
        try {
            if (blueprintFile.getName().toLowerCase().endsWith(".png")) {
                var metaOpt = de.tki.comfyuicompanion.service.impl.ComfyPngMetadataReader.readMetadata(blueprintFile);
                if (metaOpt.isPresent()) {
                    var meta = metaOpt.get();
                    if (meta.promptJson() != null && !meta.promptJson().isBlank()) {
                        return new JSONObject(meta.promptJson());
                    }
                    if (meta.workflowJson() != null && !meta.workflowJson().isBlank()) {
                        JSONObject uiJson = new JSONObject(meta.workflowJson());
                        JSONObject flattened = workflowTransformationService.flattenWorkflow(uiJson);
                        return workflowTransformationService.convertUiToApi(flattened);
                    }
                }
                return null;
            }

            String content = Files.readString(blueprintFile.toPath(), StandardCharsets.UTF_8);
            JSONObject json = new JSONObject(content);
            if (json.has("prompt") || json.keySet().stream().anyMatch(key -> {
                JSONObject node = json.optJSONObject(key);
                return node != null && node.has("class_type");
            })) {
                return json;
            }
            if (json.has("nodes")) {
                JSONObject flattened = workflowTransformationService.flattenWorkflow(json);
                return workflowTransformationService.convertUiToApi(flattened);
            }
        } catch (Exception e) {
            logger.error("⚠️ [SceneBlueprintInjector] Failed to load blueprint {}: {}", blueprintFile.getName(), e.getMessage());
        }
        return null;
    }

    /**
     * Validates whether all node class types declared in a candidate workflow prompt exist on the ComfyUI server.
     *
     * @param workflowJson the workflow prompt JSON
     * @param availableNodeClasses set of registered node class names from ComfyUI
     * @return {@code true} if all nodes are available, {@code false} if any required node class is missing
     */
    public boolean areAllNodesAvailable(JSONObject workflowJson, java.util.Set<String> availableNodeClasses) {
        if (workflowJson == null || availableNodeClasses == null || availableNodeClasses.isEmpty()) {
            return false;
        }
        JSONObject promptObj = workflowJson.has("prompt") ? workflowJson.getJSONObject("prompt") : workflowJson;
        for (String key : promptObj.keySet()) {
            JSONObject node = promptObj.optJSONObject(key);
            if (node == null) continue;
            String classType = node.optString("class_type", "");
            if (!classType.isBlank() && !availableNodeClasses.contains(classType)) {
                logger.info("ℹ️ [SceneBlueprintInjector] Blueprint node '{}' (ID: {}) is not installed on ComfyUI.", classType, key);
                return false;
            }
        }
        return true;
    }
}
