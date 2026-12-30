package de.tki.comfyuicompanion.service.render;

import de.tki.comfyuicompanion.domain.HardwareProfile;
import de.tki.comfyuicompanion.domain.HardwareTier;
import de.tki.comfyuicompanion.domain.MachineRenderPlan;
import de.tki.comfyuicompanion.service.pipeline.strategy.LtxVideoStrategy;

/**
 * Settings for GPUs below 8 GiB. LTX-Video still finishes; FastWan 5B does not
 * leave enough memory for the text encoder and the frame latent together.
 */
public final class EntryGpuRenderStrategy implements IMachineRenderStrategy {

    private static final long GIB = 1024L * 1024L * 1024L;

    @Override
    public int precedence() {
        return 20;
    }

    @Override
    public boolean appliesTo(HardwareProfile profile) {
        if (profile.tier() == HardwareTier.CPU_ONLY) {
            return false;
        }
        if (profile.vramBytes() <= 0 && !profile.hasNvidia()) {
            return false;
        }
        return profile.vramBytes() < 8L * GIB;
    }

    @Override
    public MachineRenderPlan resolve(HardwareProfile profile) {
        boolean verySmall = profile.vramBytes() > 0 && profile.vramBytes() < 6L * GIB;
        int videoWidth = verySmall ? 640 : 768;
        int videoHeight = verySmall ? 360 : 432;
        int steps = verySmall ? 20 : 24;
        int seconds = verySmall ? 4 : 5;
        String summary = "GPU with " + profile.formattedVram()
                + " VRAM. LTX-Video at " + videoWidth + "x" + videoHeight
                + ", " + steps + " steps, CFG 3.0, 24 fps. Launch profile: low VRAM.";
        return new MachineRenderPlan(
                LtxVideoStrategy.DISPLAY_NAME,
                videoWidth,
                videoHeight,
                steps,
                3.0,
                24,
                seconds,
                "background_mode",
                768,
                1024,
                576,
                verySmall ? 20 : 24,
                6.0,
                "euler",
                "normal",
                1.5,
                384,
                384,
                summary
        );
    }
}
