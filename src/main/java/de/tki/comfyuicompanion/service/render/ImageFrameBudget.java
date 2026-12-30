package de.tki.comfyuicompanion.service.render;

import de.tki.comfyuicompanion.domain.MachineRenderPlan;

/**
 * Fits a still-image request into the pixel and step budget of a {@link MachineRenderPlan}.
 * Square requests use the square side length. Every other aspect uses the landscape budget.
 */
public final class ImageFrameBudget {

    private ImageFrameBudget() {
    }

    /**
     * Width, height, and step count after the machine budget is applied.
     *
     * @param width  fitted width
     * @param height fitted height
     * @param steps  fitted sampling steps
     */
    public record Fit(int width, int height, int steps) {
    }

    /**
     * Scales an oversized image down and caps the step count.
     * A missing plan returns the request unchanged.
     *
     * @param width  requested width
     * @param height requested height
     * @param steps  requested steps
     * @param plan   machine plan, or null
     * @return fitted image
     */
    public static Fit fit(int width, int height, int steps, MachineRenderPlan plan) {
        if (plan == null || width <= 0 || height <= 0) {
            return new Fit(width, height, steps);
        }
        long cap = width == height
                ? (long) plan.imageSquare() * Math.max(1, plan.imageSquare())
                : (long) plan.landscapeWidth() * Math.max(1, plan.landscapeHeight());
        int fittedWidth = width;
        int fittedHeight = height;
        long pixels = (long) width * height;
        if (cap > 0 && pixels > cap) {
            double scale = Math.sqrt((double) cap / (double) pixels);
            fittedWidth = MachineRenderPlan.align16((int) Math.floor(width * scale));
            fittedHeight = MachineRenderPlan.align16((int) Math.floor(height * scale));
        }
        int fittedSteps = plan.imageSteps() > 0 ? Math.min(Math.max(1, steps), plan.imageSteps()) : steps;
        return new Fit(fittedWidth, fittedHeight, fittedSteps);
    }
}
