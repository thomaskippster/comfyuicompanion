package de.tki.comfyuicompanion.service.pipeline.quality;

import de.tki.comfyuicompanion.domain.Scene;
import de.tki.comfyuicompanion.service.pipeline.FastWanWorkflowBuilder;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/**
 * Builds ComfyUI API prompts for each local quality stage. The graphs use core nodes plus
 * Video Helper Suite and ComfyUI-Frame-Interpolation, and they do not contact a server.
 */
public final class VideoStageWorkflowFactory {

    public static final String FASTWAN_MODEL = FastWanWorkflowBuilder.DEFAULT_FASTWAN_MODEL;
    public static final String WAN13_MODEL = "wan2.1_t2v_1.3B_bf16.safetensors";
    public static final String WAN_CLIP = FastWanWorkflowBuilder.DEFAULT_WAN_CLIP;
    public static final String WAN_VAE = "wan2.2_vae.safetensors";
    public static final String RIFE_MODEL = "rife47.pth";
    public static final String NEGATIVE = "blurry, out of focus, static frame, frozen, morphing, ghosting, flickering, "
            + "extra limbs, deformed, watermark, text, logo, low quality, overexposed streaks, muddy colors, "
            + "different vehicle, identity change, style change, illustration, painting, anime, cartoon";

    private VideoStageWorkflowFactory() {
    }

    public static VideoStageWorkflow base(Scene scene, VideoQualitySettings settings, long seed, String filenamePrefix) {
        return base(scene, settings, seed, filenamePrefix, null);
    }

    public static VideoStageWorkflow base(Scene scene, VideoQualitySettings settings, long seed, String filenamePrefix,
                                          String startImage) {
        boolean low = settings.tier() == VideoHardwareTier.LOW_VRAM;
        int width = low ? 640 : 832;
        int height = low ? 384 : 480;
        int length = low ? 49 : 81;
        int steps = low ? 20 : 8;
        double cfg = low ? 6.0 : 1.0;
        String unet = low ? WAN13_MODEL : FASTWAN_MODEL;
        String prompt = scene != null && scene.getPrompt() != null ? scene.getPrompt() : "";
        String negative = mergeNegative(scene);
        String cleanStart = startImage != null && !startImage.isBlank() ? startImage.trim() : null;
        if (cleanStart != null && (cleanStart.contains(":") || cleanStart.startsWith("/") || cleanStart.startsWith("\\"))) {
            cleanStart = new java.io.File(cleanStart).getName();
        }

        JSONObject graph = new JSONObject();
        graph.put("1", node("UNETLoader", new JSONObject().put("unet_name", unet).put("weight_dtype", "default")));
        graph.put("2", node("CLIPLoader", new JSONObject().put("clip_name", WAN_CLIP).put("type", "wan").put("device", "default")));
        graph.put("3", node("VAELoader", new JSONObject().put("vae_name", WAN_VAE)));
        graph.put("4", node("CLIPTextEncode", new JSONObject().put("text", prompt).put("clip", link("2", 0))));
        graph.put("5", node("CLIPTextEncode", new JSONObject().put("text", negative).put("clip", link("2", 0))));
        graph.put("6", node("ModelSamplingSD3", new JSONObject().put("shift", low ? 8.0 : 5.0).put("model", link("1", 0))));
        JSONObject latent = new JSONObject()
                .put("width", width)
                .put("height", height)
                .put("length", length)
                .put("batch_size", 1)
                .put("vae", link("3", 0));
        java.util.ArrayList<String> classes = new java.util.ArrayList<>(List.of(
                "UNETLoader", "CLIPLoader", "VAELoader", "CLIPTextEncode", "ModelSamplingSD3",
                "Wan22ImageToVideoLatent", "KSampler", "VAEDecode", "CreateVideo", "SaveVideo"));
        if (cleanStart != null) {
            graph.put("12", node("LoadImage", new JSONObject().put("image", cleanStart)));
            latent.put("start_image", link("12", 0));
            classes.add("LoadImage");
        }
        graph.put("7", node("Wan22ImageToVideoLatent", latent));
        graph.put("8", node("KSampler", new JSONObject()
                .put("seed", seed)
                .put("steps", steps)
                .put("cfg", cfg)
                .put("sampler_name", "euler")
                .put("scheduler", "simple")
                .put("denoise", 1.0)
                .put("model", link("6", 0))
                .put("positive", link("4", 0))
                .put("negative", link("5", 0))
                .put("latent_image", link("7", 0))));
        graph.put("9", node("VAEDecode", new JSONObject().put("samples", link("8", 0)).put("vae", link("3", 0))));
        graph.put("10", node("CreateVideo", new JSONObject().put("fps", 16).put("images", link("9", 0))));
        graph.put("11", node("SaveVideo", new JSONObject()
                .put("filename_prefix", "video/" + filenamePrefix + "_base")
                .put("format", "auto")
                .put("codec", "auto")
                .put("video", link("10", 0))));
        return new VideoStageWorkflow(VideoStageKind.BASE, graph, List.copyOf(classes), List.of(unet, WAN_CLIP, WAN_VAE));
    }

    public static VideoStageWorkflow upscaleAndInterpolate(VideoQualitySettings settings, String sourceVideo, String filenamePrefix) {
        String upscaler = settings.upscaleModel() != null && !settings.upscaleModel().isBlank()
                ? settings.upscaleModel()
                : VideoQualitySettings.REALESRGAN_X2;
        int multiplier = Math.max(2, settings.rifeMultiplier());
        int outputFps = 16 * multiplier;

        JSONObject graph = new JSONObject();
        graph.put("1", node("VHS_LoadVideo", new JSONObject()
                .put("video", sourceVideo)
                .put("force_rate", 0)
                .put("custom_width", 0)
                .put("custom_height", 0)
                .put("frame_load_cap", 0)
                .put("skip_first_frames", 0)
                .put("select_every_nth", 1)
                .put("format", "AnimateDiff")));
        String imageSource = "1";
        List<String> classes = new java.util.ArrayList<>(List.of("VHS_LoadVideo", "VHS_VideoCombine"));
        List<String> models = new java.util.ArrayList<>();
        if (settings.upscaleEnabled()) {
            graph.put("2", node("UpscaleModelLoader", new JSONObject().put("model_name", upscaler)));
            graph.put("3", node("ImageUpscaleWithModel", new JSONObject()
                    .put("upscale_model", link("2", 0))
                    .put("image", link("1", 0))));
            imageSource = "3";
            classes.add("UpscaleModelLoader");
            classes.add("ImageUpscaleWithModel");
            models.add(upscaler);
        }
        if (settings.interpolateEnabled()) {
            graph.put("4", node("RIFE VFI", new JSONObject()
                    .put("ckpt_name", RIFE_MODEL)
                    .put("frames", link(imageSource, 0))
                    .put("clear_cache_after_n_frames", 10)
                    .put("multiplier", multiplier)
                    .put("fast_mode", true)
                    .put("ensemble", false)
                    .put("scale_factor", 1.0)));
            imageSource = "4";
            classes.add("RIFE VFI");
            models.add(RIFE_MODEL);
        }
        graph.put("5", node("VHS_VideoCombine", new JSONObject()
                .put("images", link(imageSource, 0))
                .put("frame_rate", outputFps)
                .put("loop_count", 0)
                .put("filename_prefix", "video/" + filenamePrefix + "_upscaled")
                .put("format", "video/h264-mp4")
                .put("pingpong", false)
                .put("save_output", true)));
        return new VideoStageWorkflow(VideoStageKind.UPSCALE_INTERPOLATE, graph, List.copyOf(classes), List.copyOf(models));
    }

    public static VideoStageWorkflow refine(Scene scene, VideoQualitySettings settings, long seed, String sourceVideo, String filenamePrefix) {
        double denoise = settings.refineDenoise() > 0 ? settings.refineDenoise() : 0.35;
        String prompt = scene != null && scene.getPrompt() != null ? scene.getPrompt() : "";
        JSONObject graph = new JSONObject();
        graph.put("1", node("VHS_LoadVideo", new JSONObject()
                .put("video", sourceVideo)
                .put("force_rate", 0)
                .put("custom_width", 0)
                .put("custom_height", 0)
                .put("frame_load_cap", 0)
                .put("skip_first_frames", 0)
                .put("select_every_nth", 1)
                .put("format", "AnimateDiff")));
        graph.put("2", node("UNETLoader", new JSONObject().put("unet_name", FASTWAN_MODEL).put("weight_dtype", "default")));
        graph.put("3", node("CLIPLoader", new JSONObject().put("clip_name", WAN_CLIP).put("type", "wan").put("device", "default")));
        graph.put("4", node("VAELoader", new JSONObject().put("vae_name", WAN_VAE)));
        graph.put("5", node("CLIPTextEncode", new JSONObject().put("text", prompt).put("clip", link("3", 0))));
        graph.put("6", node("CLIPTextEncode", new JSONObject().put("text", mergeNegative(scene)).put("clip", link("3", 0))));
        graph.put("7", node("VAEEncode", new JSONObject().put("pixels", link("1", 0)).put("vae", link("4", 0))));
        graph.put("8", node("KSampler", new JSONObject()
                .put("seed", seed)
                .put("steps", 10)
                .put("cfg", 1.0)
                .put("sampler_name", "euler")
                .put("scheduler", "simple")
                .put("denoise", denoise)
                .put("model", link("2", 0))
                .put("positive", link("5", 0))
                .put("negative", link("6", 0))
                .put("latent_image", link("7", 0))));
        graph.put("9", node("VAEDecode", new JSONObject().put("samples", link("8", 0)).put("vae", link("4", 0))));
        String images = "9";
        List<String> classes = new java.util.ArrayList<>(List.of(
                "VHS_LoadVideo", "UNETLoader", "CLIPLoader", "VAELoader", "CLIPTextEncode",
                "VAEEncode", "KSampler", "VAEDecode", "VHS_VideoCombine"));
        List<String> models = new java.util.ArrayList<>(List.of(FASTWAN_MODEL, WAN_CLIP, WAN_VAE));
        if (settings.faceRestoreEnabled()) {
            graph.put("10", node("FaceRestoreModelLoader", new JSONObject().put("model_name", "codeformer-v0.1.0.pth")));
            graph.put("11", node("FaceRestoreCFWithModel", new JSONObject()
                    .put("facerestore_model", link("10", 0))
                    .put("image", link("9", 0))
                    .put("facedetection", "retinaface_resnet50")
                    .put("codeformer_fidelity", 0.7)));
            images = "11";
            classes.add("FaceRestoreModelLoader");
            classes.add("FaceRestoreCFWithModel");
            models.add("codeformer-v0.1.0.pth");
        }
        graph.put("12", node("VHS_VideoCombine", new JSONObject()
                .put("images", link(images, 0))
                .put("frame_rate", 32)
                .put("loop_count", 0)
                .put("filename_prefix", "video/" + filenamePrefix + "_refined")
                .put("format", "video/h264-mp4")
                .put("pingpong", false)
                .put("save_output", true)));
        return new VideoStageWorkflow(VideoStageKind.REFINE, graph, List.copyOf(classes), List.copyOf(models));
    }

    public static VideoStageWorkflow still(Scene scene, long seed, String filenamePrefix) {
        String prompt = scene != null && scene.getPrompt() != null ? scene.getPrompt() : "";
        JSONObject graph = new JSONObject();
        graph.put("1", node("CheckpointLoaderSimple", new JSONObject().put("ckpt_name", "sd_xl_base_1.0.safetensors")));
        graph.put("2", node("CLIPTextEncode", new JSONObject().put("text", prompt).put("clip", link("1", 1))));
        graph.put("3", node("CLIPTextEncode", new JSONObject().put("text", mergeNegative(scene)).put("clip", link("1", 1))));
        graph.put("4", node("EmptyLatentImage", new JSONObject().put("width", 832).put("height", 480).put("batch_size", 1)));
        graph.put("5", node("KSampler", new JSONObject()
                .put("seed", seed)
                .put("steps", 20)
                .put("cfg", 6.0)
                .put("sampler_name", "dpmpp_2m")
                .put("scheduler", "karras")
                .put("denoise", 1.0)
                .put("model", link("1", 0))
                .put("positive", link("2", 0))
                .put("negative", link("3", 0))
                .put("latent_image", link("4", 0))));
        graph.put("6", node("VAEDecode", new JSONObject().put("samples", link("5", 0)).put("vae", link("1", 2))));
        graph.put("7", node("SaveImage", new JSONObject().put("filename_prefix", "video/" + filenamePrefix + "_still").put("images", link("6", 0))));
        return new VideoStageWorkflow(VideoStageKind.STILL, graph,
                List.of("CheckpointLoaderSimple", "CLIPTextEncode", "EmptyLatentImage", "KSampler", "VAEDecode", "SaveImage"),
                List.of("sd_xl_base_1.0.safetensors"));
    }

    private static String mergeNegative(Scene scene) {
        if (scene == null || scene.getNegativePrompt() == null || scene.getNegativePrompt().isBlank()) {
            return NEGATIVE;
        }
        return scene.getNegativePrompt().trim() + ", " + NEGATIVE;
    }

    private static JSONObject node(String classType, JSONObject inputs) {
        JSONObject node = new JSONObject();
        node.put("class_type", classType);
        node.put("inputs", inputs);
        return node;
    }

    private static JSONArray link(String nodeId, int outputIndex) {
        return new JSONArray().put(nodeId).put(outputIndex);
    }
}
