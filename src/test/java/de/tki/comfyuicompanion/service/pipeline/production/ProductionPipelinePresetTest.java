package de.tki.comfyuicompanion.service.pipeline.production;

import de.tki.comfyuicompanion.domain.Scene;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductionPipelinePresetTest {

    @Test
    void presetsExposeDistinctPacingAndMixes() {
        assertTrue(ProductionPipelinePreset.ANIMATED_EXPLAINER.narrationMix()
                > ProductionPipelinePreset.DOCUMENTARY_MONTAGE.narrationMix());
        assertTrue(ProductionPipelinePreset.DOCUMENTARY_MONTAGE.musicMix()
                > ProductionPipelinePreset.ANIMATED_EXPLAINER.musicMix());
        assertTrue(ProductionPipelinePreset.PRODUCT_TEASER.secondsPerScene()
                < ProductionPipelinePreset.CINEMATIC.secondsPerScene());
        assertEquals("Problem", ProductionPipelinePreset.PRODUCT_TEASER.roleAt(0));
        assertEquals("Call to action", ProductionPipelinePreset.PRODUCT_TEASER.roleAt(3));
    }

    @Test
    void beatsCoverThePlannedDuration() {
        List<ProductionPipelinePreset.Beat> beats = ProductionPipelinePreset.CINEMATIC.beats(20);
        double sum = beats.stream().mapToDouble(ProductionPipelinePreset.Beat::seconds).sum();
        assertEquals(20, sum, 0.6);
        assertEquals(3, beats.size());
    }

    @Test
    void timingWritesFramesAndLeavesAChosenTransitionAlone() {
        Scene first = new Scene("s1", "hook");
        first.setTransitionType("wipe");
        first.setTransitionDuration(0.2);
        Scene second = new Scene("s2", "close");
        ProductionPipelinePreset.CINEMATIC.applyTiming(List.of(first, second), List.of(2.0, 4.0));

        assertEquals(0, first.getStartFrame());
        assertEquals(60, first.getEndFrame());
        assertEquals("wipe", first.getTransitionType());
        assertEquals(60, second.getStartFrame());
        assertEquals(180, second.getEndFrame());
        assertEquals("crossfade", second.getTransitionType());
    }

    @Test
    void shortIdeasKeepThePresetSceneCount() {
        assertEquals(6, ProductionPipelinePreset.ANIMATED_EXPLAINER.suggestSceneCount("Why the sky is blue"));
        assertTrue(ProductionPipelinePreset.DOCUMENTARY_MONTAGE.suggestSceneCount(
                "Rain on the platform. A train arrives. Lights flicker. Someone waits. The city exhales. Dawn comes.")
                >= 3);
    }
}
