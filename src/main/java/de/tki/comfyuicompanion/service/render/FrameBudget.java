package de.tki.comfyuicompanion.service.render;

import de.tki.comfyuicompanion.domain.MachineRenderPlan;

/**
 * Fits a requested video frame into the pixel, duration, and frame-rate budget
 * of a {@link MachineRenderPlan} while keeping the original aspect ratio.
 */
public final class FrameBudget {

    private FrameBudget() {
    }

    /**
     * Width, height, duration, and frame rate after the machine budget is applied.
     *
     * @param width           fitted width
     * @param height          fitted height
     * @param durationSeconds fitted scene length
     * @param framesPerSecond fitted frame rate
     */
    public record Fit(int width, int height, float durationSeconds, float framesPerSecond) {
    }

    /**
     * Scales an oversized frame down to the plan and caps scene length.
     * A missing plan only aligns dimensions to a multiple of 16.
     *
     * @param width           requested width
     * @param height          requested height
     * @param durationSeconds requested scene length in seconds
     * @param fallbackFps     frame rate used when the plan does not name one
     * @param plan            machine plan, or null
     * @return fitted frame
     */
    public static Fit fit(int width, int height, float durationSeconds, float fallbackFps, MachineRenderPlan plan) {
        int safeWidth = width > 0 ? width : (plan != null ? plan.videoWidth() : 832);
        int safeHeight = height > 0 ? height : (plan != null ? plan.videoHeight() : 480);
        float duration = durationSeconds > 0 ? durationSeconds : 5f;
        float fps = fallbackFps > 0 ? fallbackFps : 16f;

        if (plan == null) {
            return new Fit(MachineRenderPlan.align16(safeWidth), MachineRenderPlan.align16(safeHeight), duration, fps);
        }

        long requestedPixels = (long) safeWidth * safeHeight;
        long cap = (long) plan.videoWidth() * Math.max(1, plan.videoHeight());
        if (requestedPixels > cap && safeHeight > 0) {
            double aspect = (double) safeWidth / safeHeight;
            int targetWidth = plan.videoWidth();
            int targetHeight = (int) Math.round(targetWidth / aspect);
            safeWidth = targetWidth;
            safeHeight = targetHeight;
        }
        if (plan.maxSceneSeconds() > 0 && duration > plan.maxSceneSeconds()) {
            duration = plan.maxSceneSeconds();
        }
        if (plan.framesPerSecond() > 0) {
            fps = plan.framesPerSecond();
        }
        return new Fit(
                MachineRenderPlan.align16(safeWidth),
                MachineRenderPlan.align16(safeHeight),
                duration,
                fps
        );
    }
}
