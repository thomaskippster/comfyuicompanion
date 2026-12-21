package de.tki.comfyuicompanion.service.pipeline.production;

/**
 * Values the Video Architect panel hands to a production run.
 *
 * @param idea master idea, used as the stable identity of the run
 * @param preset production shape
 * @param resume when true, a saved manifest for the same idea is continued
 * @param referenceClip optional local clip whose duration guides pacing
 * @param requestedModel display name of the selected ComfyUI recipe, or blank
 * @param width output width
 * @param height output height
 * @param vramGib detected VRAM in gibibytes, 0 when the machine is CPU-only, or null when unknown
 */
public record ProductionChoices(
        String idea,
        ProductionPipelinePreset preset,
        boolean resume,
        String referenceClip,
        String requestedModel,
        int width,
        int height,
        Double vramGib
) {
    public ProductionChoices {
        idea = idea == null ? "" : idea.trim();
        preset = preset == null ? ProductionPipelinePreset.CINEMATIC : preset;
        referenceClip = referenceClip == null ? "" : referenceClip.trim();
        requestedModel = requestedModel == null ? "" : requestedModel.trim();
    }

    /**
     * @return a copy that prefers the live run dimensions and idea
     */
    public ProductionChoices withRun(String nextIdea, int nextWidth, int nextHeight, String model) {
        return new ProductionChoices(
                nextIdea == null || nextIdea.isBlank() ? idea : nextIdea,
                preset,
                resume,
                referenceClip,
                model == null || model.isBlank() ? requestedModel : model,
                nextWidth > 0 ? nextWidth : width,
                nextHeight > 0 ? nextHeight : height,
                vramGib);
    }
}
