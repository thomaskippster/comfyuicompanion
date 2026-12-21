package de.tki.comfyuicompanion.service.pipeline.production;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductionPreflightTest {

    @Test
    void planReportsDurationAssetsAndRouting() {
        ModelRoutingAdvisor.RoutingDecision routing = ModelRoutingAdvisor.route(
                ProductionPipelinePreset.ANIMATED_EXPLAINER,
                "Text to Video (LTX-Video 0.9.5)",
                12.0,
                false);
        ProductionPreflight.PreflightPlan plan = ProductionPreflight.plan(
                ProductionPipelinePreset.ANIMATED_EXPLAINER,
                4, 16, 1280, 720, routing,
                true, false, true, true, true,
                "No reference clip.");

        assertEquals(4, plan.sceneCount());
        assertEquals(16, plan.durationSeconds(), 0.1);
        assertTrue(plan.assetCount() > 4);
        assertFalse(plan.composeBlocked());
        assertTrue(plan.oneLine().contains("Animated explainer"));
        assertTrue(plan.oneLine().contains("LTX-Video"));
        assertTrue(plan.lines().stream().anyMatch(line -> line.contains("1280×720")));
        assertTrue(plan.warnings().isEmpty());
    }

    @Test
    void missingFfmpegBlocksComposeAndMissingProbeOnlyWarns() {
        ModelRoutingAdvisor.RoutingDecision routing = ModelRoutingAdvisor.route(
                ProductionPipelinePreset.PRODUCT_TEASER, "FastWan 5B", 16.0, false);
        ProductionPreflight.PreflightPlan plan = ProductionPreflight.plan(
                ProductionPipelinePreset.PRODUCT_TEASER,
                4, 10, 720, 1280, routing,
                false, true, false, false, false,
                null);

        assertTrue(plan.composeBlocked());
        assertTrue(plan.oneLine().contains("blocked"));
        assertTrue(plan.blockers().get(0).contains("FFmpeg"));
        assertTrue(plan.warnings().stream().anyMatch(line -> line.contains("ffprobe")));
        assertTrue(plan.warnings().stream().anyMatch(line -> line.contains("narration")));
    }

    @Test
    void slowFfmpegDoesNotBlock() {
        ModelRoutingAdvisor.RoutingDecision routing = ModelRoutingAdvisor.route(
                ProductionPipelinePreset.CINEMATIC, "FastWan 5B", 16.0, false);
        ProductionPreflight.PreflightPlan plan = ProductionPreflight.plan(
                ProductionPipelinePreset.CINEMATIC,
                2, 10, 1280, 720, routing,
                false, false, true, true, true,
                null);

        assertFalse(plan.composeBlocked());
        assertTrue(plan.warnings().stream().anyMatch(line -> line.contains("did not answer")));
    }
}
