package de.tki.comfyuicompanion.service.render;

import de.tki.comfyuicompanion.domain.HardwareProfile;
import de.tki.comfyuicompanion.domain.HardwareTier;
import de.tki.comfyuicompanion.domain.MachineRenderPlan;
import de.tki.comfyuicompanion.domain.Scene;
import de.tki.comfyuicompanion.service.pipeline.SceneBlueprintInjector;
import de.tki.comfyuicompanion.service.pipeline.strategy.LtxVideoStrategy;
import de.tki.comfyuicompanion.service.pipeline.strategy.Wan22FastWan5BStrategy;
import de.tki.comfyuicompanion.service.pipeline.strategy.Wan22VideoStrategy;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class MachineRenderPlannerTest {

    private static final long GIB = 1024L * 1024L * 1024L;

    private final MachineRenderPlanner planner = new MachineRenderPlanner();

    @Test
    void cpuReportingFourteenPointSixGigabytesUsesTheSixteenGigabytePlan() {
        long reportedRam = (long) (14.6 * GIB);
        HardwareProfile profile = new HardwareProfile("N/A", 0L, reportedRam, 4, false, HardwareTier.CPU_ONLY);
        MachineRenderPlan plan = planner.resolve(profile);

        assertEquals(LtxVideoStrategy.DISPLAY_NAME, plan.videoModel());
        assertEquals(768, plan.videoWidth());
        assertEquals(432, plan.videoHeight());
        assertEquals(20, plan.videoSteps());
        assertEquals(24, plan.framesPerSecond());
        assertEquals(4, plan.maxSceneSeconds());
        assertEquals("cpu_mode", plan.launchProfileId());
    }

    @Test
    void cpuWithSixteenGigabytesAndFourCoresUsesLtxAt768() {
        HardwareProfile profile = new HardwareProfile("N/A", 0L, 16L * GIB, 4, false, HardwareTier.CPU_ONLY);
        MachineRenderPlan plan = planner.resolve(profile);

        assertEquals(LtxVideoStrategy.DISPLAY_NAME, plan.videoModel());
        assertEquals(768, plan.videoWidth());
        assertEquals(432, plan.videoHeight());
        assertEquals(20, plan.videoSteps());
        assertEquals(3.0, plan.videoCfg(), 0.001);
        assertEquals(24, plan.framesPerSecond());
        assertEquals(4, plan.maxSceneSeconds());
        assertEquals("cpu_mode", plan.launchProfileId());
        assertEquals(768, plan.imageSquare());
        assertEquals(1024, plan.landscapeWidth());
        assertEquals(576, plan.landscapeHeight());
        assertTrue(plan.summary().contains("768x432"));
        assertTrue(plan.summary().contains("20 steps"));
    }

    @Test
    void eightGigabyteGpuUsesFastWanAtNativeSize() {
        HardwareProfile profile = new HardwareProfile("NVIDIA GeForce RTX 3060", 8L * GIB, 32L * GIB, 8, true, HardwareTier.BUDGET);
        MachineRenderPlan plan = planner.resolve(profile);

        assertEquals(Wan22FastWan5BStrategy.DISPLAY_NAME, plan.videoModel());
        assertEquals(832, plan.videoWidth());
        assertEquals(480, plan.videoHeight());
        assertEquals(6, plan.videoSteps());
        assertEquals(1.0, plan.videoCfg(), 0.001);
        assertEquals(16, plan.framesPerSecond());
        assertEquals("flux_sd3_fp8", plan.launchProfileId());
    }

    @Test
    void sixteenGigabyteGpuStaysOnFastWanInsteadOfWan14B() {
        HardwareProfile profile = new HardwareProfile("NVIDIA GeForce RTX 4080", 16L * GIB, 32L * GIB, 16, true, HardwareTier.HIGH_END);
        MachineRenderPlan plan = planner.resolve(profile);

        assertEquals(Wan22FastWan5BStrategy.DISPLAY_NAME, plan.videoModel());
        assertEquals(1280, plan.videoWidth());
        assertEquals(720, plan.videoHeight());
        assertEquals(8, plan.videoSteps());
        assertEquals("standard_mode", plan.launchProfileId());
    }

    @Test
    void twentyFourGigabyteGpuUsesWan14BAt720p() {
        HardwareProfile profile = new HardwareProfile("NVIDIA GeForce RTX 4090", 24L * GIB, 64L * GIB, 24, true, HardwareTier.HIGH_END);
        MachineRenderPlan plan = planner.resolve(profile);

        assertEquals(Wan22VideoStrategy.DISPLAY_NAME, plan.videoModel());
        assertEquals(1280, plan.videoWidth());
        assertEquals(720, plan.videoHeight());
        assertEquals(30, plan.videoSteps());
        assertEquals(3.5, plan.videoCfg(), 0.001);
        assertEquals("beast_mode", plan.launchProfileId());
        assertEquals(5, plan.maxSceneSeconds());
    }

    @Test
    void frameBudgetDownscalesWithoutUpscalingASmallerFrame() {
        MachineRenderPlan plan = planner.resolve(new HardwareProfile("N/A", 0L, 16L * GIB, 4, false, HardwareTier.CPU_ONLY));
        FrameBudget.Fit oversized = FrameBudget.fit(1920, 1080, 8f, 16f, plan);
        assertEquals(768, oversized.width());
        assertEquals(432, oversized.height());
        assertEquals(4f, oversized.durationSeconds(), 0.001);
        assertEquals(24f, oversized.framesPerSecond(), 0.001);

        FrameBudget.Fit smaller = FrameBudget.fit(512, 288, 3f, 16f, plan);
        assertEquals(512, smaller.width());
        assertEquals(288, smaller.height());
        assertEquals(3f, smaller.durationSeconds(), 0.001);
    }

    @Test
    void blueprintKeepsSamplerStepsAboveEight() {
        SceneBlueprintInjector injector = new SceneBlueprintInjector();
        JSONObject node = new JSONObject()
                .put("class_type", "KSampler")
                .put("inputs", new JSONObject().put("steps", 4).put("cfg", 1.0).put("seed", 1));
        JSONObject workflow = new JSONObject().put("1", node);
        Scene scene = new Scene("S1", "A quiet harbor at dawn", 0, 120, "", "");
        scene.setSteps(20);
        scene.setCfgScale(3.5);

        injector.injectParamsIntoBlueprint(workflow, 7L, "harbor", scene);

        assertEquals(20, node.getJSONObject("inputs").getInt("steps"));
        assertEquals(3.5, node.getJSONObject("inputs").getDouble("cfg"), 0.001);
    }
}
