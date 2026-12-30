package de.tki.comfyuicompanion.service.pipeline.quality;

import de.tki.comfyuicompanion.domain.Scene;
import de.tki.comfyuicompanion.service.impl.VideoPromptOptimizer;
import de.tki.comfyuicompanion.service.workflow.ModelFallbackCatalog;
import de.tki.comfyuicompanion.ui.video.VideoScriptParser;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VideoQualityPipelineTest {

    private static final String ROCKET =
            "A rocket launch from a launch pad in the desert. People watching the launch from a train station.";

    @Test
    void rocketPromptBecomesDistinctShotsWithCameraLightingAndMotion() {
        VideoScriptParser parser = new VideoScriptParser();
        List<Scene> scenes = parser.parseStoryboardJson(null, ROCKET, 1280, 720, new VideoPromptOptimizer());

        assertEquals(4, scenes.size());
        assertEquals(8_844_221L, scenes.get(0).getSeed());
        assertEquals(8_844_224L, scenes.get(3).getSeed());
        for (Scene scene : scenes) {
            String prompt = scene.getPrompt().toLowerCase();
            assertTrue(prompt.contains("camera") || scene.getCameraMotion() != null, scene.getSceneId());
            assertTrue(prompt.contains("light") || prompt.contains("sun") || prompt.contains("daylight"), scene.getPrompt());
            assertTrue(scene.getNegativePrompt().toLowerCase().contains("static"));
            assertFalse(scene.getSfxPrompt().isBlank());
            assertTrue(VideoWorkflowValidator.problems(VideoStageWorkflowFactory.base(
                    scene, VideoQualitySettings.standard16Gb(), scene.getSeed(), scene.getSceneId()).workflow()).isEmpty());
        }
        assertTrue(scenes.get(0).getPrompt().toLowerCase().contains("launch pad"));
        assertTrue(scenes.get(3).getPrompt().toLowerCase().contains("train"));
        assertFalse(scenes.get(0).getPrompt().equals(scenes.get(1).getPrompt()));
    }

    @Test
    void sixteenGigPlanHasBaseUpscaleAndRefine() {
        Scene scene = rocket().get(1);
        List<VideoStageWorkflow> stages = VideoQualityOrchestrator.plan(
                scene, VideoQualitySettings.standard16Gb(), scene.getSeed(), "rocket_s2");

        assertEquals(List.of(VideoStageKind.BASE, VideoStageKind.UPSCALE_INTERPOLATE, VideoStageKind.REFINE),
                stages.stream().map(VideoStageWorkflow::kind).toList());

        JSONObject base = stages.get(0).workflow();
        assertEquals("Wan2_2-TI2V-5B-FastWanFullAttn_bf16.safetensors",
                base.getJSONObject("1").getJSONObject("inputs").getString("unet_name"));
        assertEquals(832, base.getJSONObject("7").getJSONObject("inputs").getInt("width"));
        assertEquals(480, base.getJSONObject("7").getJSONObject("inputs").getInt("height"));
        assertEquals(81, base.getJSONObject("7").getJSONObject("inputs").getInt("length"));
        assertEquals(8, base.getJSONObject("8").getJSONObject("inputs").getInt("steps"));
        assertEquals(1.0, base.getJSONObject("8").getJSONObject("inputs").getDouble("cfg"));
        assertTrue(base.getJSONObject("4").getJSONObject("inputs").getString("text").toLowerCase().contains("ignite")
                || base.getJSONObject("4").getJSONObject("inputs").getString("text").toLowerCase().contains("flame"));

        JSONObject upscale = stages.get(1).workflow();
        assertEquals("RIFE VFI", upscale.getJSONObject("4").getString("class_type"));
        assertEquals(2, upscale.getJSONObject("4").getJSONObject("inputs").getInt("multiplier"));
        assertEquals("RealESRGAN_x2plus.pth", upscale.getJSONObject("2").getJSONObject("inputs").getString("model_name"));

        JSONObject refine = stages.get(2).workflow();
        assertEquals(0.35, refine.getJSONObject("8").getJSONObject("inputs").getDouble("denoise"));
        assertFalse(refine.toString().contains("FaceRestoreCFWithModel"));
    }

    @Test
    void lowVramSkipsRefineAndCpuOnlyRendersAStill() {
        Scene scene = rocket().get(0);
        List<VideoStageWorkflow> low = VideoQualityOrchestrator.plan(
                scene, VideoQualitySettings.lowVram(), 10L, "low");
        assertEquals(List.of(VideoStageKind.BASE, VideoStageKind.UPSCALE_INTERPOLATE),
                low.stream().map(VideoStageWorkflow::kind).toList());
        assertEquals(640, low.get(0).workflow().getJSONObject("7").getJSONObject("inputs").getInt("width"));
        assertEquals("wan2.1_t2v_1.3B_bf16.safetensors",
                low.get(0).workflow().getJSONObject("1").getJSONObject("inputs").getString("unet_name"));

        List<VideoStageWorkflow> cpu = VideoQualityOrchestrator.plan(
                scene, VideoQualitySettings.cpuOnly(), 10L, "cpu");
        assertEquals(1, cpu.size());
        assertEquals(VideoStageKind.STILL, cpu.get(0).kind());
        assertEquals("SaveImage", cpu.get(0).workflow().getJSONObject("7").getString("class_type"));
    }

    @Test
    void faceRestoreAddsCodeFormerOnlyWhenEnabled() {
        Scene scene = rocket().get(3);
        VideoQualitySettings withFaces = new VideoQualitySettings(
                VideoHardwareTier.STANDARD_16GB, true, true, true, true, true,
                VideoQualitySettings.REALESRGAN_X2, 2, 0.35, 1L);
        VideoStageWorkflow refine = VideoQualityOrchestrator.plan(scene, withFaces, 3L, "faces").get(2);
        assertTrue(refine.nodeClasses().contains("FaceRestoreCFWithModel"));
        assertTrue(VideoWorkflowValidator.problems(refine.workflow()).isEmpty());
    }

    @Test
    void qualityBaseUsesStartImageWhenKeyframeIsPresent() {
        Scene scene = rocket().get(0);
        JSONObject withStart = VideoStageWorkflowFactory.base(
                scene, VideoQualitySettings.standard16Gb(), scene.getSeed(), scene.getSceneId(),
                "C:\\\\AI\\\\comfyuidata\\\\output\\\\Flux.1_Dev_00032_.png").workflow();

        assertEquals("LoadImage", withStart.getJSONObject("12").getString("class_type"));
        assertEquals("Flux.1_Dev_00032_.png", withStart.getJSONObject("12").getJSONObject("inputs").getString("image"));
        assertEquals("12", withStart.getJSONObject("7").getJSONObject("inputs").getJSONArray("start_image").getString(0));
        assertTrue(VideoWorkflowValidator.problems(withStart).isEmpty());

        JSONObject textOnly = VideoStageWorkflowFactory.base(
                scene, VideoQualitySettings.standard16Gb(), scene.getSeed(), scene.getSceneId()).workflow();
        assertFalse(textOnly.has("12"));
        assertFalse(textOnly.getJSONObject("7").getJSONObject("inputs").has("start_image"));
    }

    @Test
    void upscalerAndFastWanHaveDownloadUrls() {
        assertTrue(ModelFallbackCatalog.resolveUrl("RealESRGAN_x2plus.pth").contains("RealESRGAN_x2plus.pth"));
        assertTrue(ModelFallbackCatalog.resolveUrl("4x-UltraSharp.pth").contains("4x-UltraSharp.pth"));
        assertTrue(ModelFallbackCatalog.resolveUrl("Wan2_2-TI2V-5B-FastWanFullAttn_bf16.safetensors").contains("FastWan"));
    }

    private static List<Scene> rocket() {
        return CinematicStoryboardDeconstructor.tryDeconstruct(ROCKET, 1280, 720);
    }
}
