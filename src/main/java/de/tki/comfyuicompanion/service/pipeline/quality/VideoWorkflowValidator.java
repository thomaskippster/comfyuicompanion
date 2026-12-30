package de.tki.comfyuicompanion.service.pipeline.quality;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Structural checks for a ComfyUI API prompt. This does not execute the graph.
 */
public final class VideoWorkflowValidator {

    private VideoWorkflowValidator() {
    }

    /**
     * @param workflow API prompt object
     * @return human-readable problems; empty when the graph is structurally sound
     */
    public static List<String> problems(JSONObject workflow) {
        List<String> problems = new ArrayList<>();
        if (workflow == null || workflow.isEmpty()) {
            problems.add("workflow is empty");
            return problems;
        }
        JSONObject prompt = workflow.has("prompt") && workflow.get("prompt") instanceof JSONObject
                ? workflow.getJSONObject("prompt")
                : workflow;
        if (prompt.isEmpty()) {
            problems.add("prompt has no nodes");
            return problems;
        }
        for (String id : prompt.keySet()) {
            Object raw = prompt.get(id);
            if (!(raw instanceof JSONObject node)) {
                problems.add("node " + id + " is not an object");
                continue;
            }
            String classType = node.optString("class_type", "");
            if (classType.isBlank()) {
                problems.add("node " + id + " is missing class_type");
            }
            JSONObject inputs = node.optJSONObject("inputs");
            if (inputs == null) {
                problems.add("node " + id + " is missing inputs");
                continue;
            }
            for (String inputName : inputs.keySet()) {
                Object value = inputs.get(inputName);
                if (value instanceof JSONArray link) {
                    if (link.length() < 2 || !(link.get(0) instanceof String target) || !prompt.has(target)) {
                        problems.add("node " + id + " input " + inputName + " links to a missing node");
                    } else if (!(link.get(1) instanceof Integer) && !(link.get(1) instanceof Number)) {
                        problems.add("node " + id + " input " + inputName + " has a non-numeric output index");
                    } else if (((Number) link.get(1)).intValue() < 0) {
                        problems.add("node " + id + " input " + inputName + " has a negative output index");
                    }
                }
            }
        }
        return problems;
    }

    public static void requireValid(JSONObject workflow) {
        List<String> problems = problems(workflow);
        if (!problems.isEmpty()) {
            throw new IllegalArgumentException(String.join("; ", problems));
        }
    }
}
