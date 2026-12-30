package de.tki.comfyuicompanion.service.pipeline;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VideoWorkflowContinuityTest {

    @Test
    void attachContinuityReferenceTurnsTextToImageIntoImg2Img() {
        JSONObject workflow = new JSONObject();
        workflow.put("1", VideoWorkflowBuilder.makeNode("VAELoader", new JSONObject().put("vae_name", "ae.safetensors")));
        workflow.put("2", VideoWorkflowBuilder.makeNode("EmptySD3LatentImage",
                new JSONObject().put("width", 1280).put("height", 720).put("batch_size", 1)));
        workflow.put("3", VideoWorkflowBuilder.makeNode("KSampler", new JSONObject()
                .put("seed", 1)
                .put("steps", 20)
                .put("cfg", 1.0)
                .put("sampler_name", "euler")
                .put("scheduler", "simple")
                .put("denoise", 1.0)
                .put("latent_image", new org.json.JSONArray().put("2").put(0))));

        VideoWorkflowBuilder.attachContinuityReference(workflow, "Flux.1_Dev_00032_.png", 0.68);

        assertEquals("LoadImage", workflow.getJSONObject("continuity_load").getString("class_type"));
        assertEquals("Flux.1_Dev_00032_.png",
                workflow.getJSONObject("continuity_load").getJSONObject("inputs").getString("image"));
        assertEquals("VAEEncode", workflow.getJSONObject("continuity_vae_encode").getString("class_type"));
        assertEquals("continuity_vae_encode",
                workflow.getJSONObject("3").getJSONObject("inputs").getJSONArray("latent_image").getString(0));
        assertEquals(0.68, workflow.getJSONObject("3").getJSONObject("inputs").getDouble("denoise"), 0.001);
        assertTrue(workflow.getJSONObject("continuity_vae_encode").getJSONObject("inputs").getJSONArray("vae").getString(0).equals("1"));
    }
}
