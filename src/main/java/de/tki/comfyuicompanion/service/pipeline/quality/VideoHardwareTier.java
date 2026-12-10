package de.tki.comfyuicompanion.service.pipeline.quality;

/**
 * Local hardware budget used to pick the video quality pipeline.
 */
public enum VideoHardwareTier {
    /** Wan 2.2 5B base, 2x upscale, RIFE, and a light refine pass. */
    STANDARD_16GB,
    /** Wan 2.1 1.3B base and 2x upscale. The refine pass stays off. */
    LOW_VRAM,
    /** Still keyframe only. Video diffusion is not practical on CPU. */
    CPU_ONLY
}
