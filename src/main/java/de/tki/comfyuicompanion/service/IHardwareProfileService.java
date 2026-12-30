package de.tki.comfyuicompanion.service;

import de.tki.comfyuicompanion.domain.HardwareProfile;
import de.tki.comfyuicompanion.domain.MachineRenderPlan;
import de.tki.comfyuicompanion.domain.VideoPresetConfig;

/**
 * Service interface for hardware detection, performance tier classification,
 * and generating optimal Video Architect configurations.
 */
public interface IHardwareProfileService {

    /**
     * Detects or retrieves the cached hardware profile of the current system.
     *
     * @return the hardware profile
     */
    HardwareProfile getHardwareProfile();

    /**
     * Returns the recommended Video Architect preset configuration for the detected system.
     *
     * @return the recommended preset configuration
     */
    VideoPresetConfig getRecommendedVideoConfig();

    /**
     * Returns the shared quality plan for video, still images, upscale, and the ComfyUI launch profile.
     * The default is null so callers that only know the video preset keep their previous behavior.
     *
     * @return machine render plan, or null when the implementation has not computed one
     */
    default MachineRenderPlan getMachineRenderPlan() {
        return null;
    }

    /**
     * Forces a hardware re-detection (e.g. after GPU swap or driver reload).
     */
    void refreshProfile();
}
