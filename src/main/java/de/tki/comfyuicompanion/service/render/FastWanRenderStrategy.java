package de.tki.comfyuicompanion.service.render;

import de.tki.comfyuicompanion.domain.HardwareProfile;
import de.tki.comfyuicompanion.domain.MachineRenderPlan;
import de.tki.comfyuicompanion.service.pipeline.strategy.Wan22FastWan5BStrategy;

/**
 * Best video quality for 8 to 20 GiB of VRAM. Wan 2.2 5B / FastWan completes at
 * its native frame size in a handful of steps. The 14B Wan model does not.
 */
public final class FastWanRenderStrategy implements IMachineRenderStrategy {

    private static final long GIB = 1024L * 1024L * 1024L;

    @Override
    public int precedence() {
        return 30;
    }

    @Override
    public boolean appliesTo(HardwareProfile profile) {
        long vram = profile.vramBytes();
        return vram >= 8L * GIB && vram < 20L * GIB;
    }

    @Override
    public MachineRenderPlan resolve(HardwareProfile profile) {
        long vram = profile.vramBytes();
        int width = 832;
        int height = 480;
        int steps = 6;
        String profileId = "flux_sd3_fp8";
        int square = 1024;
        int landscapeWidth = 1024;
        int landscapeHeight = 576;
        int imageSteps = 24;
        if (vram >= 16L * GIB) {
            width = 1280;
            height = 720;
            steps = 8;
            profileId = "standard_mode";
            landscapeWidth = 1344;
            landscapeHeight = 768;
            imageSteps = 28;
        } else if (vram >= 12L * GIB) {
            width = 960;
            height = 544;
            steps = 8;
            profileId = "standard_mode";
            landscapeWidth = 1344;
            landscapeHeight = 768;
            imageSteps = 26;
        }
        String summary = "GPU with " + profile.formattedVram()
                + " VRAM. FastWan 5B at " + width + "x" + height
                + ", " + steps + " steps, CFG 1.0, 16 fps. Launch profile: " + profileId + ".";
        return new MachineRenderPlan(
                Wan22FastWan5BStrategy.DISPLAY_NAME,
                width,
                height,
                steps,
                1.0,
                16,
                5,
                profileId,
                square,
                landscapeWidth,
                landscapeHeight,
                imageSteps,
                5.5,
                "dpmpp_2m",
                "karras",
                2.0,
                512,
                512,
                summary
        );
    }
}
