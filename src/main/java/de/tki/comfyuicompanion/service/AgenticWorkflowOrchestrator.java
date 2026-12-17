package de.tki.comfyuicompanion.service;

import de.tki.comfyuicompanion.client.ComfyHttpClient;
import de.tki.comfyuicompanion.domain.MachineRenderPlan;
import de.tki.comfyuicompanion.domain.graph.ComfyWorkflow;
import de.tki.comfyuicompanion.domain.llm.GenerationIntent;
import de.tki.comfyuicompanion.service.graph.WorkflowBuilder;
import de.tki.comfyuicompanion.service.inspector.SafetensorsInspectorService;
import de.tki.comfyuicompanion.service.llm.LlmRoutingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import de.tki.comfyuicompanion.service.provisioning.ResourceGapAnalyzer;
import reactor.core.publisher.Mono;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

/**
 * Orchestrates the agentic workflow by translating raw user inputs through an LLM
 * into a validated, dynamic ComfyUI execution graph. It handles intent parsing,
 * hardware checks, model selection, dynamic graph building, and auto-provisioning.
 */
@Service
/**
 * Represents the agentic workflow orchestrator class.
 */
public class AgenticWorkflowOrchestrator {

    private static final Logger logger = LoggerFactory.getLogger(AgenticWorkflowOrchestrator.class);

    private final de.tki.comfyuicompanion.service.llm.ILlmRoutingService llmRoutingService;
    private final SafetensorsInspectorService inspectorService;
    private final ComfyHttpClient comfyHttpClient;
    private final ResourceGapAnalyzer gapAnalyzer;
    private IHardwareProfileService hardwareProfileService;

    public AgenticWorkflowOrchestrator(de.tki.comfyuicompanion.service.llm.ILlmRoutingService llmRoutingService,
                                       SafetensorsInspectorService inspectorService,
                                       ComfyHttpClient comfyHttpClient,
                                       ResourceGapAnalyzer gapAnalyzer) {
        this.llmRoutingService = llmRoutingService;
        this.inspectorService = inspectorService;
        this.comfyHttpClient = comfyHttpClient;
        this.gapAnalyzer = gapAnalyzer;
    }

    /**
     * Supplies the detected machine plan used for still-image size, steps, and upscale tiles.
     * Turbo, LCM, and Lightning checkpoints keep their own short sampling schedule.
     *
     * @param hardwareProfileService hardware profile service, or null
     */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setHardwareProfileService(IHardwareProfileService hardwareProfileService) {
        this.hardwareProfileService = hardwareProfileService;
    }

    /**
     * The core of the application. Translates raw user requests via the LLM into 
     * a validated, dynamic ComfyUI execution graph. Handles conditional routing like
     * FaceDetailer or upscaling based on the parsed intent.
     * 
     * @param userInput The raw input string provided by the user.
     * @return A Mono emitting the result string or client ID for the asynchronous execution.
     */
    public Mono<String> orchestrateAndRun(String userInput) {
        // --- Schritt A: Intent Parsing ---
        logger.info("Routing user request to local LLM: {}", userInput);
        GenerationIntent intent = llmRoutingService.parseUserRequest(userInput);
        logger.info("Parsed Intent - Arch: {}, Prompt: {}, Faces: {}", 
                intent.getArchitecture(), intent.getOptimizedPositivePrompt(), intent.isRequiresFaceDetailer());

        // --- Schritt B: Hardware-Check & Model-Selection ---
        de.tki.comfyuicompanion.service.provisioning.MissingResourceReport report = gapAnalyzer.analyze(intent);
        
        String finalModelName;
        boolean hasResolvedModel = report != null && !report.isMissing() && report.getResolvedModelName() != null;
        if (hasResolvedModel) {
            // Windows path separator replace just in case, ComfyUI needs forward slashes or double backslashes
            finalModelName = report.getResolvedModelName().replace("\\", "\\\\");
            logger.info("Auto-Provisioning: Using best locally available model '{}' for architecture '{}'", finalModelName, intent.getArchitecture());
        } else {
            String keyword = intent.getSuggestedCheckpointKeyword() != null ? intent.getSuggestedCheckpointKeyword() : "default";
            finalModelName = keyword + "_" + intent.getArchitecture() + ".safetensors";
            logger.info("Auto-Provisioning: No local model found. Fallback name '{}' reserved for download.", finalModelName);
        }

        // --- Schritt C: Dynamischer Graph-Bau ---
        // The builder is stateful for this specific workflow
        WorkflowBuilder builder = new WorkflowBuilder();
        
        // 1. Base Nodes
        String checkpointId = builder.addNode("CheckpointLoaderSimple")
                .param("ckpt_name", finalModelName)
                .getId();

        String clipSourceId = checkpointId;
        int clipSourceIndex = 1;

        if ("FLUX".equalsIgnoreCase(intent.getArchitecture())) {
            logger.info("FLUX architecture detected. Injecting CLIPLoader (T5XXL) to prevent 'clip input is invalid: None' errors.");
            // Use single CLIPLoader with ltxv/t5 when clip_l.safetensors is not present
            clipSourceId = builder.addNode("CLIPLoader")
                    .param("clip_name", "t5\\t5xxl_fp16.safetensors")
                    .param("type", "ltxv") // 'ltxv' erlaubt t5xxl_fp16 im ComfyUI
                    .getId();
            clipSourceIndex = 0;
        }

        String positiveId = builder.addNode("CLIPTextEncode")
                .param("text", intent.getOptimizedPositivePrompt())
                .link("clip", clipSourceId, clipSourceIndex)
                .getId();

        String negativeId = builder.addNode("CLIPTextEncode")
                .param("text", "ugly, blurry, deformed, low quality")
                .link("clip", clipSourceId, clipSourceIndex)
                .getId();

        MachineRenderPlan renderPlan = hardwareProfileService != null ? hardwareProfileService.getMachineRenderPlan() : null;

        int width = renderPlan != null ? renderPlan.imageSquare() : 1024;
        int height = renderPlan != null ? renderPlan.imageSquare() : 1024;
        if ("16:9".equals(intent.getTargetAspectRatio())) {
            width = renderPlan != null ? renderPlan.landscapeWidth() : 1344;
            height = renderPlan != null ? renderPlan.landscapeHeight() : 768;
        }

        String emptyLatentId = builder.addNode("EmptyLatentImage")
                .param("width", width).param("height", height).param("batch_size", 1).getId();

        int steps = renderPlan != null ? renderPlan.imageSteps() : 20;
        double cfg = renderPlan != null ? renderPlan.imageCfg() : 7.0;
        String samplerName = renderPlan != null ? renderPlan.samplerName() : "euler";
        String scheduler = renderPlan != null ? renderPlan.scheduler() : "normal";
        int faceGuide = renderPlan != null ? renderPlan.faceGuideSize() : 256;
        double upscaleBy = renderPlan != null ? renderPlan.upscaleBy() : 2.0;
        int tileSize = renderPlan != null ? renderPlan.tileSize() : 512;

        String lowerModelName = finalModelName.toLowerCase();
        if (lowerModelName.contains("turbo") || lowerModelName.contains("lcm") || lowerModelName.contains("lightning") || "z_image_turbo_bf16.safetensors".equals(lowerModelName)) {
            logger.info("Turbo model detected ({}). Reducing steps and CFG to prevent noise artifacts.", finalModelName);
            steps = 4;
            cfg = 1.5;
            samplerName = "lcm";
            scheduler = "sgm_uniform";
        }

        String samplerId = builder.addNode("KSampler")
                .param("seed", System.currentTimeMillis() % 1000000)
                .param("steps", steps).param("cfg", cfg)
                .param("sampler_name", samplerName).param("scheduler", scheduler).param("denoise", 1.0)
                .link("model", checkpointId, 0)
                .link("positive", positiveId, 0)
                .link("negative", negativeId, 0)
                .link("latent_image", emptyLatentId, 0).getId();

        String vaeDecodeId = builder.addNode("VAEDecode")
                .link("samples", samplerId, 0).link("vae", checkpointId, 2).getId();

        // 3. Conditional Routing: FaceDetailer
        String finalOutputLink = vaeDecodeId; // By default, the image flows directly from VAE into the SaveImage node
        
        if (intent.isRequiresFaceDetailer()) {
            logger.info("Conditional Routing: Injecting FaceDetailer and BboxDetector nodes.");
            
            String bboxDetectorId = builder.addNode("BboxDetectorSEGS")
                    .param("detector_model", "bbox/face_yolov8m.pt").getId();

            String faceDetailerId = builder.addNode("FaceDetailer")
                    .param("guide_size", faceGuide)
                    .param("guide_size_for", true)
                    .param("max_size", 768)
                    .param("seed", System.currentTimeMillis() % 1000000)
                    .param("steps", steps).param("cfg", cfg) // Apply identical turbo settings
                    .param("sampler_name", samplerName).param("scheduler", scheduler).param("denoise", 0.35)
                    .link("image", finalOutputLink, 0) // Baut auf dem bisherigen Output auf (VAE oder vorheriger Node)
                    .link("model", checkpointId, 0)
                    .link("clip", clipSourceId, clipSourceIndex)
                    .link("vae", checkpointId, 2)
                    .link("positive", positiveId, 0)
                    .link("negative", negativeId, 0)
                    .link("bbox_detector", bboxDetectorId, 0).getId();
            
            // Re-route the final link so the next node captures FaceDetailer output
            finalOutputLink = faceDetailerId; 
        }

        // 4. Conditional Routing: Upscaling
        if (intent.isRequiresUpscaling()) {
            logger.info("Conditional Routing: Injecting UltimateSDUpscale for high-resolution output.");
            
            String upscaleModelId = builder.addNode("UpscaleModelLoader")
                    .param("model_name", "4x-UltraSharp.pth").getId(); // Standard Upscaler Model (Beispiel)

            String ultimateUpscaleId = builder.addNode("UltimateSDUpscale")
                    .param("upscale_by", upscaleBy)
                    .param("seed", System.currentTimeMillis() % 1000000)
                    .param("steps", steps).param("cfg", cfg)
                    .param("sampler_name", samplerName).param("scheduler", scheduler).param("denoise", 0.2)
                    .param("mode_type", "Linear")
                    .param("tile_width", tileSize).param("tile_height", tileSize)
                    .param("mask_blur", 8).param("tile_padding", 32)
                    .param("seam_fix_mode", "None").param("seam_fix_denoise", 1.0)
                    .param("seam_fix_width", 64).param("seam_fix_mask_blur", 8)
                    .param("seam_fix_padding", 16).param("force_uniform_tiles", true)
                    .link("image", finalOutputLink, 0)
                    .link("model", checkpointId, 0)
                    .link("positive", positiveId, 0)
                    .link("negative", negativeId, 0)
                    .link("vae", checkpointId, 2)
                    .link("upscale_model", upscaleModelId, 0).getId();
            
            finalOutputLink = ultimateUpscaleId;
        }

        builder.addNode("SaveImage")
                .param("filename_prefix", "Cognitive_Router")
                .link("images", finalOutputLink, 0);

        // --- Step D: Execution via Auto-Provisioning Pipeline ---
        ComfyWorkflow workflow = builder.build();
        String clientId = UUID.randomUUID().toString();
        
        logger.info("Passing execution to Auto-Provisioning Engine... (ClientID: {})", clientId);
        // Delegate to ResourceGapAnalyzer which provisions missing models before async execution
        return gapAnalyzer.resolveGapAndExecute(intent, workflow, clientId);
    }
}
