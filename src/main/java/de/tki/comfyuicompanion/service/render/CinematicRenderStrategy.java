package de.tki.comfyuicompanion.service.render;

import de.tki.comfyuicompanion.domain.HardwareProfile;
import de.tki.comfyuicompanion.domain.MachineRenderPlan;
import de.tki.comfyuicompanion.service.pipeline.strategy.Wan22VideoStrategy;

/**
 * Best video quality for 20 GiB of VRAM and above. Wan 2.2 14B at 720p is the
 * highest resolution that stays stable. 1080p video latents still exhaust a 24 GiB card.
 */
public final class CinematicRenderStrategy implements IMachineRenderStrategy {

    private static final long GIB = 1024L * 1024L * 1024L;

    @Override
    public int precedence() {
        return 40;
    }

    @Override
    public boolean appliesTo(HardwareProfile profile) {
        return profile.vramBytes() >= 20L * GIB;
    }

    @Override
    public MachineRenderPlan resolve(HardwareProfile profile) {
        int seconds = profile.vramBytes() >= 40L * GIB ? 6 : 5;
        int steps = profile.vramBytes() >= 40L * GIB ? 32 : 30;
        String summary = "GPU with " + profile.formattedVram()
                + " VRAM. Wan 2.2 at 1280x720, " + steps + " steps, CFG 3.5, 16 fps, "
                + seconds + " second clips. Launch profile: high VRAM.";
        return new MachineRenderPlan(
                Wan22VideoStrategy.DISPLAY_NAME,
                1280,
                720,
                steps,
                3.5,
                16,
                seconds,
                "beast_mode",
                1024,
                1344,
                768,
                30,
                4.5,
                "dpmpp_2m",
                "karras",
                2.0,
                512,
                768,
                summary
        );
    }
}
