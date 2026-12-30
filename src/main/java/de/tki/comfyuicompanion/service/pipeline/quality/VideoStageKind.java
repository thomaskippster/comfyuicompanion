package de.tki.comfyuicompanion.service.pipeline.quality;

/**
 * One pass of the local video pipeline. Passes run one after another so only one heavy model is resident.
 */
public enum VideoStageKind {
    BASE("Base video", "FastWan 2.2 5B, about 10–14 GB, roughly 2–6 minutes for 5 seconds at 832×480 on a 16 GB GPU"),
    UPSCALE_INTERPOLATE("Upscale and interpolate", "RealESRGAN x2 plus RIFE, about 4–8 GB, roughly 1–3 minutes after the base model is unloaded"),
    REFINE("Refine", "Second FastWan pass at low denoise, about 10–14 GB, roughly 1–3 minutes"),
    STILL("CPU still", "Single keyframe with an image checkpoint. Video diffusion needs a GPU");

    private final String title;
    private final String budget;

    VideoStageKind(String title, String budget) {
        this.title = title;
        this.budget = budget;
    }

    public String title() {
        return title;
    }

    public String budget() {
        return budget;
    }
}
