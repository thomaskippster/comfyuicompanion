package de.tki.comfyuicompanion.service.pipeline;

import de.tki.comfyuicompanion.domain.MachineRenderPlan;
import de.tki.comfyuicompanion.domain.Scene;
import de.tki.comfyuicompanion.service.IHardwareProfileService;
import de.tki.comfyuicompanion.service.IVideoVramOptimizer;
import de.tki.comfyuicompanion.service.render.FrameBudget;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Service component responsible for synthesizing optimized ComfyUI execution graphs
 * specifically for the Wan 2.2 5B / FastWan model family (Wan2_2-TI2V-5B).
 * Tailored for 16 GB VRAM GPUs (e.g. RTX 5080/4080) with 6-8 sampling steps and CFG 1.0.
 */
@Component
public class FastWanWorkflowBuilder {

    private static final Logger log = LoggerFactory.getLogger(FastWanWorkflowBuilder.class);

    public static final String DEFAULT_FASTWAN_MODEL = "Wan2_2-TI2V-5B-FastWanFullAttn_bf16.safetensors";
    public static final String DEFAULT_WAN_CLIP = "umt5_xxl_fp8_e4m3fn_scaled.safetensors";
    public static final String DEFAULT_WAN_VAE = "wan2.2_vae.safetensors";

    private final ComfyNodeInspectionClient inspectionClient;
    private final IVideoVramOptimizer vramOptimizer;
    private final de.tki.comfyuicompanion.service.IFileSystemLinkService fileSystemLinkService;
    private final IHardwareProfileService hardwareProfileService;

    public FastWanWorkflowBuilder() {
        this(null, null, null);
    }

    public FastWanWorkflowBuilder(ComfyNodeInspectionClient inspectionClient, IVideoVramOptimizer vramOptimizer) {
        this(inspectionClient, vramOptimizer, null, null);
    }

    public FastWanWorkflowBuilder(
            ComfyNodeInspectionClient inspectionClient,
            IVideoVramOptimizer vramOptimizer,
            de.tki.comfyuicompanion.service.IFileSystemLinkService fileSystemLinkService) {
        this(inspectionClient, vramOptimizer, fileSystemLinkService, null);
    }

    /**
     * @param inspectionClient       node and model inspection client
     * @param vramOptimizer          VRAM optimization pipeline
     * @param fileSystemLinkService  filesystem link helper
     * @param hardwareProfileService detected machine plan, optional
     */
    @Autowired
    public FastWanWorkflowBuilder(
            @Autowired(required = false) ComfyNodeInspectionClient inspectionClient,
            @Autowired(required = false) IVideoVramOptimizer vramOptimizer,
            @Autowired(required = false) de.tki.comfyuicompanion.service.IFileSystemLinkService fileSystemLinkService,
            @Autowired(required = false) IHardwareProfileService hardwareProfileService) {
        this.inspectionClient = inspectionClient != null ? inspectionClient : new ComfyNodeInspectionClient();
        this.vramOptimizer = vramOptimizer != null ? vramOptimizer : new VideoVramOptimizer();
        this.fileSystemLinkService = fileSystemLinkService != null ? fileSystemLinkService : new de.tki.comfyuicompanion.service.impl.FileSystemLinkService();
        this.hardwareProfileService = hardwareProfileService;
    }

    /**
     * Synthesizes a native ComfyUI video execution graph for FastWan 5B.
     *
     * @param serverUrl active ComfyUI endpoint URL
     * @param scene target scene parameters
     * @param speakerImage optional keyframe / consistency image
     * @param seed random generation seed
     * @param filenamePrefix output filename prefix
     * @param availableUnets list of UNETs reported by ComfyUI
     * @param availableCheckpoints list of checkpoints reported by ComfyUI
     * @param availableClips list of text encoders reported by ComfyUI
     * @param availableVaes list of VAEs reported by ComfyUI
     * @return executable API prompt payload
     */
    public JSONObject generateFastWanWorkflowJson(
            String serverUrl,
            Scene scene,
            String speakerImage,
            long seed,
            String filenamePrefix,
            List<String> availableUnets,
            List<String> availableCheckpoints,
            List<String> availableClips,
            List<String> availableVaes) {

        String promptText = scene.getPrompt() != null ? scene.getPrompt() : "";
        JSONObject workflowJson = new JSONObject();

        String unetName = resolveFastWanModel(availableUnets, availableCheckpoints);
        String clipName = resolveClip(availableClips);
        String vaeName = resolveVae(availableVaes);

        int width = scene.getWidth() > 0 ? scene.getWidth() : 832;
        int height = scene.getHeight() > 0 ? scene.getHeight() : 480;
        float duration = 5.0f;
        if (scene.getEndFrame() > scene.getStartFrame()) {
            duration = Math.max(1.0f, (scene.getEndFrame() - scene.getStartFrame()) / 24.0f);
        }
        float fps = 16.0f;
        MachineRenderPlan renderPlan = hardwareProfileService != null ? hardwareProfileService.getMachineRenderPlan() : null;
        if (renderPlan != null) {
            FrameBudget.Fit fit = FrameBudget.fit(width, height, duration, fps, renderPlan);
            width = fit.width();
            height = fit.height();
            duration = fit.durationSeconds();
            fps = fit.framesPerSecond();
        }
        width = Math.max(256, (width / 32) * 32);
        height = Math.max(256, (height / 32) * 32);

        // FastWan 5B full attention is optimized for 6 sampling steps and CFG 1.0
        int plannedSteps = renderPlan != null ? renderPlan.videoSteps() : 6;
        int steps = (scene.getSteps() > 0 && scene.getSteps() <= 12) ? scene.getSteps() : Math.min(12, Math.max(1, plannedSteps));
        double plannedCfg = renderPlan != null ? renderPlan.videoCfg() : 1.0;
        double cfg = (scene.getCfgScale() > 0 && scene.getCfgScale() <= 3.0) ? scene.getCfgScale() : Math.min(3.0, Math.max(0.5, plannedCfg));

        String baseNegative = "blurry, out of focus, distorted, abstract blobs, static, artifacts, watermark, low quality, worst quality";
        String negativePrompt = (scene.getNegativePrompt() != null && !scene.getNegativePrompt().isBlank())
                ? (scene.getNegativePrompt().trim() + ", " + baseNegative)
                : baseNegative;

        // 1. Model & Conditioning Loaders
        workflowJson.put("10", makeNode("VAELoader", new JSONObject().put("vae_name", vaeName)));
        workflowJson.put("11", makeNode("CLIPLoader", new JSONObject().put("clip_name", clipName).put("type", "wan").put("device", "default")));
        workflowJson.put("12", makeNode("UNETLoader", new JSONObject().put("unet_name", unetName).put("weight_dtype", "default")));

        // 2. Prompt Encoding
        workflowJson.put("20", makeNode("CLIPTextEncode", new JSONObject().put("text", negativePrompt).put("clip", link("11", 0))));
        workflowJson.put("21", makeNode("CLIPTextEncode", new JSONObject().put("text", promptText).put("clip", link("11", 0))));

        // 3. Duration & Frame Math
        workflowJson.put("30", makeNode("PrimitiveFloat", new JSONObject().put("value", duration)));
        workflowJson.put("31", makeNode("PrimitiveFloat", new JSONObject().put("value", fps)));
        workflowJson.put("32", makeNode("ComfyMathExpression", new JSONObject().put("expression", "floor(a * b + 1)").put("values.a", link("30", 0)).put("values.b", link("31", 0))));

        // 4. Source Image Conditioning (Image-to-Video) or Blank Latents (Text-to-Video)
        String cleanSpeakerImage = null;
        if (speakerImage != null && !speakerImage.trim().isEmpty()) {
            String trimmed = speakerImage.trim();
            if (trimmed.contains(":") || trimmed.startsWith("/") || trimmed.startsWith("\\")) {
                cleanSpeakerImage = new java.io.File(trimmed).getName();
            } else {
                cleanSpeakerImage = trimmed;
            }
        }

        boolean useWan22Latent = inspectionClient == null
                || inspectionClient.isNodeClassAvailable(serverUrl, "Wan22ImageToVideoLatent")
                || !inspectionClient.isNodeClassAvailable(serverUrl, "WanImageToVideo");

        if (useWan22Latent) {
            JSONObject latentInputs = new JSONObject()
                    .put("vae", link("10", 0))
                    .put("width", width)
                    .put("height", height)
                    .put("length", link("32", 1))
                    .put("batch_size", 1);

            if (cleanSpeakerImage != null) {
                workflowJson.put("40", makeNode("LoadImage", new JSONObject().put("image", cleanSpeakerImage)));
                latentInputs.put("start_image", link("40", 0));
            }

            workflowJson.put("50", makeNode("Wan22ImageToVideoLatent", latentInputs));

            workflowJson.put("60", makeNode("KSampler", new JSONObject()
                    .put("seed", seed)
                    .put("steps", steps)
                    .put("cfg", cfg)
                    .put("sampler_name", "euler")
                    .put("scheduler", "simple")
                    .put("denoise", 1.0)
                    .put("model", link("12", 0))
                    .put("positive", link("21", 0))
                    .put("negative", link("20", 0))
                    .put("latent_image", link("50", 0))));
        } else {
            JSONObject wanInputs = new JSONObject()
                    .put("width", width)
                    .put("height", height)
                    .put("length", link("32", 1))
                    .put("batch_size", 1)
                    .put("positive", link("21", 0))
                    .put("negative", link("20", 0))
                    .put("vae", link("10", 0));

            if (cleanSpeakerImage != null) {
                workflowJson.put("40", makeNode("LoadImage", new JSONObject().put("image", cleanSpeakerImage)));
                wanInputs.put("start_image", link("40", 0));
            }

            workflowJson.put("50", makeNode("WanImageToVideo", wanInputs));

            workflowJson.put("60", makeNode("KSampler", new JSONObject()
                    .put("seed", seed)
                    .put("steps", steps)
                    .put("cfg", cfg)
                    .put("sampler_name", "euler")
                    .put("scheduler", "simple")
                    .put("denoise", 1.0)
                    .put("model", link("12", 0))
                    .put("positive", link("50", 0))
                    .put("negative", link("50", 1))
                    .put("latent_image", link("50", 2))));
        }

        // 6. Decode & Video Export
        workflowJson.put("70", makeNode("VAEDecode", new JSONObject().put("samples", link("60", 0)).put("vae", link("10", 0))));
        workflowJson.put("80", makeNode("CreateVideo", new JSONObject().put("fps", link("31", 0)).put("images", link("70", 0))));
        workflowJson.put("90", makeNode("SaveVideo", new JSONObject().put("filename_prefix", "video/" + filenamePrefix).put("format", "auto").put("codec", "auto").put("video", link("80", 0))));

        if (vramOptimizer != null && vramOptimizer.is16GbOptimizationActive()) {
            vramOptimizer.optimizeWorkflowFor16Gb(workflowJson);
        }

        log.info("⚡ [FastWanWorkflowBuilder] Synthesized FastWan 5B execution graph ({} steps, CFG {}, {}x{}).", steps, cfg, width, height);
        return workflowJson;
    }

    /**
     * Resolves the exact FastWan 5B diffusion model filename from available options.
     */
    public String resolveFastWanModel(List<String> unets, List<String> checkpoints) {
        if (unets != null) {
            for (String u : unets) {
                String low = u.toLowerCase();
                if (low.contains("fastwan") || (low.contains("wan2_2") && low.contains("5b")) || low.contains("wan2.2-ti2v-5b")) {
                    return u;
                }
            }
        }
        if (checkpoints != null) {
            for (String c : checkpoints) {
                String low = c.toLowerCase();
                if (low.contains("fastwan") || (low.contains("wan2_2") && low.contains("5b")) || low.contains("wan2.2-ti2v-5b")) {
                    return c;
                }
            }
        }
        return DEFAULT_FASTWAN_MODEL;
    }

    private String resolveClip(List<String> clips) {
        if (clips != null) {
            for (String c : clips) {
                String low = c.toLowerCase();
                if (low.contains("umt5") || low.contains("wan")) {
                    return c;
                }
            }
        }
        return DEFAULT_WAN_CLIP;
    }

    public String resolveVae(List<String> vaes) {
        if (vaes != null) {
            // FastWan 5B utilizes 48 latent channels and strictly requires the Wan 2.2 VAE
            for (String v : vaes) {
                String low = v.toLowerCase();
                if (low.contains("wan2.2") || low.contains("wan_2.2") || low.contains("wan2_2")) {
                    return v;
                }
            }
            for (String v : vaes) {
                String low = v.toLowerCase();
                if (low.contains("wan")) {
                    return v;
                }
            }
        }
        return DEFAULT_WAN_VAE;
    }

    /**
     * Ensures a filesystem link exists between checkpoints and diffusion_models
     * using IFileSystemLinkService so that the model can be loaded by UNETLoader without duplicating 10 GB.
     *
     * @param comfyPath the active ComfyUI directory
     */
    public void ensureDiffusionModelLinked(String comfyPath) {
        if (comfyPath == null || comfyPath.isBlank()) return;
        Path ckptPath = Path.of(comfyPath, "models", "checkpoints", DEFAULT_FASTWAN_MODEL);
        Path diffPath = Path.of(comfyPath, "models", "diffusion_models", DEFAULT_FASTWAN_MODEL);

        if (Files.exists(ckptPath) && !Files.exists(diffPath)) {
            var result = fileSystemLinkService.createFileLink(diffPath, ckptPath);
            if (result.success()) {
                log.info("🔗 [FastWanWorkflowBuilder] Established {} link for FastWan 5B model in diffusion_models folder.", result.linkType());
            } else {
                log.warn("⚠️ [FastWanWorkflowBuilder] Could not link FastWan model via {}: {}", result.linkType(), result.message());
            }
        }
    }

    private static JSONObject makeNode(String classType, JSONObject inputs) {
        JSONObject node = new JSONObject();
        node.put("class_type", classType);
        node.put("inputs", inputs);
        return node;
    }

    private static JSONArray link(String nodeId, int outputIndex) {
        return new JSONArray().put(nodeId).put(outputIndex);
    }
}
