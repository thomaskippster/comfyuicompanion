package de.tki.comfyuicompanion.service.pipeline.production;

/**
 * Lifecycle of one stage inside a production manifest.
 */
public enum StageStatus {
    PENDING,
    RUNNING,
    COMPLETED,
    FAILED,
    SKIPPED
}
