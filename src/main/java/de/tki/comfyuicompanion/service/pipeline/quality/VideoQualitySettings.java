package de.tki.comfyuicompanion.service.pipeline.quality;

/**
 * User-facing switches for the local multi-stage video pipeline.
 *
 * @param tier hardware budget
 * @param qualityBaseEnabled generate the base clip with the 16 GB FastWan graph instead of a heavier auto-detected model
 * @param upscaleEnabled spatial upscale after the base clip
 * @param interpolateEnabled RIFE frame interpolation after the upscale
 * @param refineEnabled low-denoise video refine after interpolation
 * @param faceRestoreEnabled optional CodeFormer pass; off for wide shots such as a launch
 * @param upscaleModel filename inside ComfyUI {@code models/upscale_models}
 * @param rifeMultiplier frame multiplier, typically 2
 * @param refineDenoise denoise strength of the refine sampler, about 0.30–0.40
 * @param masterSeed reproducible seed; each scene adds its index
 */
public record VideoQualitySettings(
        VideoHardwareTier tier,
        boolean qualityBaseEnabled,
        boolean upscaleEnabled,
        boolean interpolateEnabled,
        boolean refineEnabled,
        boolean faceRestoreEnabled,
        String upscaleModel,
        int rifeMultiplier,
        double refineDenoise,
        long masterSeed
) {
    public static final String REALESRGAN_X2 = "RealESRGAN_x2plus.pth";
    public static final String ULTRASHARP_4X = "4x-UltraSharp.pth";

    public static VideoQualitySettings standard16Gb() {
        return new VideoQualitySettings(
                VideoHardwareTier.STANDARD_16GB,
                true, true, true, true, false,
                REALESRGAN_X2, 2, 0.35, 8_844_221L);
    }

    public static VideoQualitySettings lowVram() {
        return new VideoQualitySettings(
                VideoHardwareTier.LOW_VRAM,
                true, true, true, false, false,
                REALESRGAN_X2, 2, 0.30, 8_844_221L);
    }

    public static VideoQualitySettings cpuOnly() {
        return new VideoQualitySettings(
                VideoHardwareTier.CPU_ONLY,
                true, false, false, false, false,
                REALESRGAN_X2, 2, 0.35, 8_844_221L);
    }

    public VideoQualitySettings withStageFlags(boolean upscale, boolean interpolate, boolean refine, boolean faceRestore) {
        return new VideoQualitySettings(tier, qualityBaseEnabled, upscale, interpolate, refine, faceRestore,
                upscaleModel, rifeMultiplier, refineDenoise, masterSeed);
    }

    public VideoQualitySettings withTier(VideoHardwareTier next) {
        return switch (next) {
            case LOW_VRAM -> lowVram();
            case CPU_ONLY -> cpuOnly();
            case STANDARD_16GB -> standard16Gb().withStageFlags(upscaleEnabled, interpolateEnabled, refineEnabled, faceRestoreEnabled);
        };
    }
}
