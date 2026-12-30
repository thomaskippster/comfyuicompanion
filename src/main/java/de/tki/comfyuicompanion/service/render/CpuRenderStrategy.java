package de.tki.comfyuicompanion.service.render;

import de.tki.comfyuicompanion.domain.HardwareProfile;
import de.tki.comfyuicompanion.domain.HardwareTier;
import de.tki.comfyuicompanion.domain.MachineRenderPlan;
import de.tki.comfyuicompanion.service.pipeline.strategy.LtxVideoStrategy;

/**
 * Best finishable video and still-image settings for a machine with no dedicated GPU.
 * LTX-Video is the only diffusion model that stays practical on CPU, so resolution,
 * step count, and clip length scale with RAM and core count instead of a single floor.
 */
public final class CpuRenderStrategy implements IMachineRenderStrategy {

    private static final long GIB = 1024L * 1024L * 1024L;

    @Override
    public int precedence() {
        return 10;
    }

    @Override
    public boolean appliesTo(HardwareProfile profile) {
        if (profile.tier() == HardwareTier.CPU_ONLY) {
            return true;
        }
        return profile.vramBytes() <= 0 && !profile.hasNvidia();
    }

    @Override
    public MachineRenderPlan resolve(HardwareProfile profile) {
        long ram = profile.systemRamBytes();
        int cores = Math.max(1, profile.cpuCores());
        String memory = profile.formattedRam();

        if (ram <= 0 || ram < 8L * GIB) {
            return ltx(512, 288, 12, 12, 3, 512, 768, 432, 18, 6.0, 1.25, 256, 256,
                    "CPU with " + memory + " RAM. LTX-Video at 512x288, 12 steps, 12 fps, 3 second clips.");
        }
        if (ram >= 30L * GIB && cores >= 8) {
            return ltx(960, 544, 24, 24, 5, 1024, 1344, 768, 28, 6.5, 1.5, 512, 512,
                    "CPU with " + cores + " cores and " + memory + " RAM. LTX-Video at 960x544, 24 steps, 24 fps.");
        }
        // A 16 GiB machine often reports about 14.6 GiB through the JVM, so 14 GiB is the floor for that class.
        if (ram >= 14L * GIB && cores >= 8) {
            return ltx(768, 512, 24, 24, 5, 1024, 1024, 576, 26, 6.5, 1.5, 384, 384,
                    "CPU with " + cores + " cores and " + memory + " RAM. LTX-Video at 768x512, 24 steps, 24 fps.");
        }
        if (ram >= 14L * GIB) {
            return ltx(768, 432, 20, 24, 4, 768, 1024, 576, 24, 7.0, 1.5, 384, 384,
                    "CPU with " + cores + " cores and " + memory + " RAM. LTX-Video at 768x432, 20 steps, CFG 3.0, 24 fps, 4 second clips.");
        }
        return ltx(640, 360, 16, 16, 4, 768, 1024, 576, 20, 6.5, 1.25, 320, 320,
                "CPU with " + memory + " RAM. LTX-Video at 640x360, 16 steps, 16 fps, 4 second clips.");
    }

    private static MachineRenderPlan ltx(int videoWidth, int videoHeight, int videoSteps,
                                          int fps, int seconds, int square, int landscapeWidth, int landscapeHeight,
                                          int imageSteps, double imageCfg, double upscaleBy, int tile, int faceGuide,
                                          String summary) {
        return new MachineRenderPlan(
                LtxVideoStrategy.DISPLAY_NAME,
                videoWidth,
                videoHeight,
                videoSteps,
                3.0,
                fps,
                seconds,
                "cpu_mode",
                square,
                landscapeWidth,
                landscapeHeight,
                imageSteps,
                imageCfg,
                "euler",
                "normal",
                upscaleBy,
                tile,
                faceGuide,
                summary + " Launch profile: CPU."
        );
    }
}
