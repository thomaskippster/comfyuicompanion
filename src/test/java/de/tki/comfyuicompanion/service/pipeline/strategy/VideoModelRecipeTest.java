package de.tki.comfyuicompanion.service.pipeline.strategy;

import de.tki.comfyuicompanion.domain.VideoPresetConfig;
import de.tki.comfyuicompanion.service.pipeline.production.ProductionPipelinePreset;
import de.tki.comfyuicompanion.ui.video.VideoArchitectConfigPanel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VideoModelRecipeTest {

    @Test
    void eachCurrentModelStartsFromItsOwnRecipe() {
        VideoPresetConfig wan = new Wan22VideoStrategy(null, null, null).getDefaultPreset(false);
        assertEquals(1280, wan.defaultWidth());
        assertEquals(720, wan.defaultHeight());
        assertEquals(30, wan.defaultSteps());
        assertEquals(3.5, wan.defaultCfg(), 0.001);

        VideoPresetConfig wanSmall = new Wan22VideoStrategy(null, null, null).getDefaultPreset(true);
        assertEquals(832, wanSmall.defaultWidth());
        assertEquals(480, wanSmall.defaultHeight());
        assertEquals(20, wanSmall.defaultSteps());

        VideoPresetConfig ltx = new LtxVideoStrategy(null, null, null).getDefaultPreset(false);
        assertEquals(768, ltx.defaultWidth());
        assertEquals(512, ltx.defaultHeight());
        assertEquals(24, ltx.defaultSteps());
        assertEquals(3.0, ltx.defaultCfg(), 0.001);

        VideoPresetConfig fast = new Wan22FastWan5BStrategy(null, null, null).getDefaultPreset(false);
        assertEquals(832, fast.defaultWidth());
        assertEquals(6, fast.defaultSteps());
        assertEquals(1.0, fast.defaultCfg(), 0.001);

        VideoPresetConfig hunyuan = new HunyuanVideoStrategy(null, null, null).getDefaultPreset(true);
        assertEquals(848, hunyuan.defaultWidth());
        assertEquals(480, hunyuan.defaultHeight());
        assertEquals(6.0, hunyuan.defaultCfg(), 0.001);

        VideoPresetConfig i2v = new Wan21ImageToVideoStrategy(null, null, null).getDefaultPreset(false);
        assertEquals(720, i2v.defaultWidth());
        assertEquals(1280, i2v.defaultHeight());
        assertEquals(5.0, i2v.defaultCfg(), 0.001);
    }

    @Test
    void settingsColumnHidesTheSamplerFieldsUntilFineTune() {
        VideoArchitectConfigPanel panel = new VideoArchitectConfigPanel(null, null, null);
        assertFalse(panel.isFineTuneOpen());
        java.awt.Container sampling = panel.getVideoStepsSpinner().getParent();
        while (sampling != null && !(sampling instanceof de.tki.comfyuicompanion.ui.video.VideoSamplingParamsPanel)) {
            sampling = sampling.getParent();
        }
        assertFalse(sampling.isVisible());
        assertEquals(Wan22VideoStrategy.DISPLAY_NAME, panel.getSelectedModel());
        assertEquals(1280, panel.getVideoWidth());
        assertEquals(30, panel.getVideoSteps());
        assertEquals(ProductionPipelinePreset.CINEMATIC, panel.currentChoices().preset());
        assertTrue(panel.currentChoices().resume());
        assertTrue(panel.currentChoices().idea().contains("rocket"));
    }
}
