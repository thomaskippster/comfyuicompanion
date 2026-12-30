package de.tki.comfyuicompanion.service.pipeline.quality;

/**
 * Process-wide quality settings written by the Video Architect panel and read by the scene runner.
 */
public final class VideoQualitySettingsHolder {

    private static volatile VideoQualitySettings current = VideoQualitySettings.standard16Gb();

    private VideoQualitySettingsHolder() {
    }

    public static VideoQualitySettings current() {
        VideoQualitySettings value = current;
        return value != null ? value : VideoQualitySettings.standard16Gb();
    }

    public static void set(VideoQualitySettings settings) {
        current = settings != null ? settings : VideoQualitySettings.standard16Gb();
    }
}
