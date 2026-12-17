package de.tki.comfyuicompanion.service.pipeline.quality;

import org.json.JSONObject;

import java.util.List;

/**
 * One executable ComfyUI API prompt plus the assets that stage expects on disk.
 *
 * @param kind stage
 * @param workflow API-format prompt object (node id to class_type/inputs)
 * @param nodeClasses ComfyUI class types this stage submits
 * @param modelFiles weights the stage names inside its loaders
 */
public record VideoStageWorkflow(
        VideoStageKind kind,
        JSONObject workflow,
        List<String> nodeClasses,
        List<String> modelFiles
) {
}
