package de.tki.comfyuicompanion.domain;

/**
 * Immutable snapshot of the best generation settings the detected machine can sustain.
 * Video, image, upscale, and launch-profile decisions share this one plan so each
 * function does not invent its own resolution or step count.
 *
 * @param videoModel        display name of the video model to preselect
 * @param videoWidth        recommended video width in pixels
 * @param videoHeight       recommended video height in pixels
 * @param videoSteps        sampling steps for the recommended video model
 * @param videoCfg          classifier-free guidance for the recommended video model
 * @param framesPerSecond   playback frame rate the model was tuned for
 * @param maxSceneSeconds   longest scene that should be generated in one pass
 * @param launchProfileId   ComfyUI launch profile that matches this machine
 * @param imageSquare       square image side length
 * @param landscapeWidth    16:9 image width
 * @param landscapeHeight   16:9 image height
 * @param imageSteps        sampling steps for still images
 * @param imageCfg          guidance scale for still images
 * @param samplerName       ComfyUI sampler name for still images
 * @param scheduler         ComfyUI scheduler name for still images
 * @param upscaleBy         upscale factor when an upscale pass is requested
 * @param tileSize          tile edge length for tiled decode and upscale
 * @param faceGuideSize     face-detail guide size in pixels
 * @param summary           English description shown in the Video Architect
 */
public record MachineRenderPlan(
        String videoModel,
        int videoWidth,
        int videoHeight,
        int videoSteps,
        double videoCfg,
        int framesPerSecond,
        int maxSceneSeconds,
        String launchProfileId,
        int imageSquare,
        int landscapeWidth,
        int landscapeHeight,
        int imageSteps,
        double imageCfg,
        String samplerName,
        String scheduler,
        double upscaleBy,
        int tileSize,
        int faceGuideSize,
        String summary
) {

    /**
     * Aligns a pixel dimension down to a multiple of 16, never below 256.
     *
     * @param value raw pixel count
     * @return aligned pixel count
     */
    public static int align16(int value) {
        int floored = Math.max(256, value) / 16 * 16;
        return Math.max(256, floored);
    }

    /**
     * Projects this plan onto the Video Architect preset record the UI already binds.
     *
     * @return preset consumed by the Video Architect controls
     */
    public VideoPresetConfig toVideoPreset() {
        return new VideoPresetConfig(
                videoModel,
                videoWidth,
                videoHeight,
                videoSteps,
                videoCfg,
                127,
                launchProfileId,
                summary
        );
    }
}
