package de.tki.comfyuicompanion.service.pipeline.production;

/**
 * Ordered stages of one Video Architect production run.
 */
public enum ProductionStage {
    PLAN,
    SCRIPT,
    ASSETS,
    EDIT,
    COMPOSE,
    REVIEW;

    /**
     * @return the first stage that is not completed, or {@link #REVIEW} when every stage is done
     */
    public static ProductionStage firstOpen(java.util.Map<ProductionStage, StageStatus> stages) {
        for (ProductionStage stage : values()) {
            StageStatus status = stages.get(stage);
            if (status != StageStatus.COMPLETED && status != StageStatus.SKIPPED) {
                return stage;
            }
        }
        return REVIEW;
    }
}
