package de.tki.comfyuicompanion.service.pipeline.quality;

import de.tki.comfyuicompanion.domain.Scene;

import java.util.ArrayList;
import java.util.List;

/**
 * Orders the local quality stages and builds a validated workflow for each one.
 */
public final class VideoQualityOrchestrator {

    private VideoQualityOrchestrator() {
    }

    public static List<VideoStageWorkflow> plan(Scene scene, VideoQualitySettings settings, long seed, String filenamePrefix) {
        return plan(scene, settings, seed, filenamePrefix, null);
    }

    public static List<VideoStageWorkflow> plan(Scene scene, VideoQualitySettings settings, long seed, String filenamePrefix,
                                                String startImage) {
        VideoQualitySettings active = settings != null ? settings : VideoQualitySettings.standard16Gb();
        List<VideoStageWorkflow> stages = new ArrayList<>();
        if (active.tier() == VideoHardwareTier.CPU_ONLY) {
            stages.add(validate(VideoStageWorkflowFactory.still(scene, seed, filenamePrefix)));
            return stages;
        }
        VideoStageWorkflow base = validate(VideoStageWorkflowFactory.base(scene, active, seed, filenamePrefix, startImage));
        stages.add(base);
        if (active.upscaleEnabled() || active.interpolateEnabled()) {
            stages.add(validate(VideoStageWorkflowFactory.upscaleAndInterpolate(
                    active, "video/" + filenamePrefix + "_base_00001.mp4", filenamePrefix)));
        }
        if (active.refineEnabled() && active.tier() == VideoHardwareTier.STANDARD_16GB) {
            String source = (active.upscaleEnabled() || active.interpolateEnabled())
                    ? "video/" + filenamePrefix + "_upscaled_00001.mp4"
                    : "video/" + filenamePrefix + "_base_00001.mp4";
            stages.add(validate(VideoStageWorkflowFactory.refine(scene, active, seed + 1, source, filenamePrefix)));
        }
        return List.copyOf(stages);
    }

    private static VideoStageWorkflow validate(VideoStageWorkflow stage) {
        VideoWorkflowValidator.requireValid(stage.workflow());
        return stage;
    }
}
