package de.tki.comfyuicompanion.service.pipeline.production;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModelRoutingAdvisorTest {

    @Test
    void selectedModelIsKeptWhenVramFits() {
        ModelRoutingAdvisor.RoutingDecision decision = ModelRoutingAdvisor.route(
                ProductionPipelinePreset.CINEMATIC,
                "FastWan 5B (Wan 2.2 - 16GB VRAM)",
                16.0,
                false);

        assertEquals("wan-2.2-fastwan-5b", decision.modelId());
        assertFalse(decision.usedFallback());
        assertTrue(decision.reason().contains("Hardware 40/40"));
        assertTrue(decision.reason().contains("preset"));
        assertEquals(10, decision.estimatedVramGb(), 0.1);
    }

    @Test
    void wan22NameDoesNotCollapseIntoFastWan() {
        ModelRoutingAdvisor.RoutingDecision decision = ModelRoutingAdvisor.route(
                ProductionPipelinePreset.CINEMATIC,
                "Text to Video (Wan 2.2)",
                16.0,
                false);

        assertEquals("wan-2.2", decision.modelId());
        assertFalse(decision.usedFallback());
    }

    @Test
    void heavyModelFallsBackWhenVramIsTooSmall() {
        ModelRoutingAdvisor.RoutingDecision decision = ModelRoutingAdvisor.route(
                ProductionPipelinePreset.ANIMATED_EXPLAINER,
                "Text to Video (Hunyuan Video 1.5)",
                8.0,
                false);

        assertTrue(decision.usedFallback());
        assertEquals("ltx-video", decision.modelId());
        assertTrue(decision.reason().contains("Hunyuan"));
        assertEquals("Text to Video (Hunyuan Video 1.5)", decision.fallbackDisplayName());
    }

    @Test
    void startImagePrefersImageToVideo() {
        ModelRoutingAdvisor.RoutingDecision decision = ModelRoutingAdvisor.route(
                ProductionPipelinePreset.PRODUCT_TEASER,
                "",
                10.0,
                true);

        assertEquals("wan-2.1-i2v", decision.modelId());
        assertTrue(decision.reason().contains("continuity 20/20"));
    }

    @Test
    void cpuOnlyUsesStillImages() {
        ModelRoutingAdvisor.RoutingDecision decision = ModelRoutingAdvisor.route(
                ProductionPipelinePreset.CINEMATIC,
                "FastWan 5B (Wan 2.2 - 16GB VRAM)",
                0.0,
                false);

        assertTrue(decision.usedFallback());
        assertEquals("image-fallback", decision.modelId());
        assertTrue(decision.reason().contains("0.0 GB"));
    }

    @Test
    void unknownVramIsCalledOutAndAssumesTwelveGigabytes() {
        ModelRoutingAdvisor.RoutingDecision decision = ModelRoutingAdvisor.route(
                ProductionPipelinePreset.CINEMATIC,
                "Text to Video (Wan 2.2)",
                null,
                false);

        assertTrue(decision.vramAssumed());
        assertTrue(decision.usedFallback());
        assertTrue(decision.reason().contains("12 GB"));
    }
}
