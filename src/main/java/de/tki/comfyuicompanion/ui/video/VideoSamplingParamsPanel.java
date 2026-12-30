package de.tki.comfyuicompanion.ui.video;

import de.tki.comfyuicompanion.domain.video.VideoResolutionPreset;
import de.tki.comfyuicompanion.domain.video.VideoResolutionRegistry;
import de.tki.comfyuicompanion.service.impl.ConfigService;
import de.tki.comfyuicompanion.service.pipeline.quality.VideoHardwareTier;
import de.tki.comfyuicompanion.service.pipeline.quality.VideoQualitySettings;
import de.tki.comfyuicompanion.service.pipeline.quality.VideoQualitySettingsHolder;
import de.tki.comfyuicompanion.ui.ThemeManager;

import javax.swing.*;
import java.awt.*;
import de.tki.comfyuicompanion.ui.UiKit;

/**
 * Panel encapsulating controls for video output dimensions (width, height, duration),
 * sampling generation parameters (steps, CFG scale, motion bucket), and 16 GB VRAM optimizations.
 */
public class VideoSamplingParamsPanel extends JPanel {

    private final JSpinner videoWidthSpinner;
    private final JSpinner videoHeightSpinner;
    private final JSpinner videoDurationSpinner;
    private final JSpinner videoStepsSpinner;
    private final JSpinner videoCfgSpinner;
    private final JSpinner videoMotionSpinner;
    private final JCheckBox chk16GbOpt;
    private final JCheckBox chkFrameChaining;
    private final JCheckBox chkTwoPhase;
    private final JComboBox<String> cmbLocalLlm;
    private final JCheckBox chkLipSync;
    private final JComboBox<String> cmbLipSyncEngine;
    private final JComboBox<String> cmbResolution;
    private final ConfigService configService;
    private final VideoResolutionRegistry resolutionRegistry;

    /**
     * Constructs a new VideoSamplingParamsPanel with default configuration.
     */
    public VideoSamplingParamsPanel() {
        this(null);
    }

    /**
     * Constructs a new VideoSamplingParamsPanel bound to the provided configuration service.
     *
     * @param configService the configuration service
     */
    public VideoSamplingParamsPanel(ConfigService configService) {
        this.configService = configService;
        this.resolutionRegistry = new VideoResolutionRegistry();
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);
        setAlignmentX(Component.LEFT_ALIGNMENT);

        // 4. Output Dimensions & Duration
        JLabel lblDimensions = new JLabel("Output Dimensions & Duration");
        lblDimensions.putClientProperty("FlatLaf.styleClass", "h4");
        lblDimensions.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(lblDimensions);
        add(Box.createVerticalStrut(5));

        videoWidthSpinner = new JSpinner(new SpinnerNumberModel(1280, 256, 3840, 16));
        videoHeightSpinner = new JSpinner(new SpinnerNumberModel(720, 256, 2160, 16));
        videoDurationSpinner = new JSpinner(new SpinnerNumberModel(5, 1, 60, 1));

        JPanel resRow = new JPanel(new BorderLayout(6, 0));
        resRow.setOpaque(false);
        resRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        resRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        JLabel lblRes = new JLabel("Resolution Preset:");
        lblRes.setFont(UiKit.font(Font.PLAIN, 11));
        cmbResolution = new JComboBox<>(resolutionRegistry.getDisplayNames());
        cmbResolution.setFont(UiKit.font(Font.PLAIN, 12));
        cmbResolution.addActionListener(e -> {
            int idx = cmbResolution.getSelectedIndex();
            if (idx >= 0 && idx < resolutionRegistry.getAllPresets().size()) {
                VideoResolutionPreset preset = resolutionRegistry.getAllPresets().get(idx);
                if (preset.width() > 0 && preset.height() > 0) {
                    videoWidthSpinner.setValue(preset.width());
                    videoHeightSpinner.setValue(preset.height());
                }
            }
        });
        resRow.add(lblRes, BorderLayout.WEST);
        resRow.add(cmbResolution, BorderLayout.CENTER);
        add(resRow);
        add(Box.createVerticalStrut(6));

        JPanel sizeRow = new JPanel(new GridLayout(1, 3, 8, 0));
        sizeRow.setOpaque(false);
        sizeRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        sizeRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));

        sizeRow.add(createSpinnerPanel("Width", videoWidthSpinner));
        sizeRow.add(createSpinnerPanel("Height", videoHeightSpinner));
        sizeRow.add(createSpinnerPanel("Scene Sec", videoDurationSpinner));
        videoWidthSpinner.addChangeListener(e -> syncResolutionFromSpinners());
        videoHeightSpinner.addChangeListener(e -> syncResolutionFromSpinners());
        add(sizeRow);
        add(Box.createVerticalStrut(16));

        // 5. Generation & Sampling Parameters
        JLabel lblSampler = new JLabel("Generation & Sampling Parameters");
        lblSampler.putClientProperty("FlatLaf.styleClass", "h4");
        lblSampler.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(lblSampler);
        add(Box.createVerticalStrut(5));


        JPanel samplerRow = new JPanel(new GridLayout(1, 3, 8, 0));
        samplerRow.setOpaque(false);
        samplerRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        samplerRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));

        videoStepsSpinner = new JSpinner(new SpinnerNumberModel(30, 1, 100, 1));
        videoStepsSpinner.setToolTipText("Sampling steps. 25-30 steps is recommended for high detail in Wan 2.1 / DiT video models.");
        videoCfgSpinner = new JSpinner(new SpinnerNumberModel(3.5, 0.5, 20.0, 0.5));
        videoCfgSpinner.setToolTipText("Guidance scale. For Wan 2.1 video diffusion, 3.0 to 4.0 is optimal for photorealism. Higher values cause over-saturation and jitter.");
        videoMotionSpinner = new JSpinner(new SpinnerNumberModel(127, 1, 255, 1));
        samplerRow.add(createSpinnerPanel("Steps", videoStepsSpinner));
        samplerRow.add(createSpinnerPanel("CFG Scale", videoCfgSpinner));
        samplerRow.add(createSpinnerPanel("Motion Bucket", videoMotionSpinner));
        add(samplerRow);
        add(Box.createVerticalStrut(16));

        // 6. 16 GB VRAM & Pipeline Optimization
        JLabel lblOpt = new JLabel("16 GB VRAM & Pipeline Optimization");
        lblOpt.putClientProperty("FlatLaf.styleClass", "h4");
        lblOpt.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(lblOpt);
        add(Box.createVerticalStrut(6));

        chk16GbOpt = new JCheckBox("16 GB Optimization (CPU CLIP & Tiled VAE)",
                configService != null ? configService.is16GbVramOptimizationEnabled() : true);
        chk16GbOpt.setToolTipText("Forces CLIP text encoders to CPU and applies VAEDecodeTiled to prevent OOM errors on 16 GB GPUs.");
        chk16GbOpt.setFont(UiKit.font(Font.PLAIN, 12));
        chk16GbOpt.setAlignmentX(Component.LEFT_ALIGNMENT);
        chk16GbOpt.addActionListener(e -> {
            if (configService != null) {
                configService.set16GbVramOptimizationEnabled(chk16GbOpt.isSelected());
            }
        });
        add(chk16GbOpt);
        add(Box.createVerticalStrut(4));

        chkFrameChaining = new JCheckBox("Continuous Shot (Last-Frame Chaining)",
                configService != null ? configService.isLastFrameChainingEnabled() : true);
        chkFrameChaining.setToolTipText("Feeds the final frame of the previous scene as the starting keyframe for the next scene.");
        chkFrameChaining.setFont(UiKit.font(Font.PLAIN, 12));
        chkFrameChaining.setAlignmentX(Component.LEFT_ALIGNMENT);
        chkFrameChaining.addActionListener(e -> {
            if (configService != null) {
                configService.setLastFrameChainingEnabled(chkFrameChaining.isSelected());
            }
        });
        add(chkFrameChaining);
        add(Box.createVerticalStrut(4));

        chkTwoPhase = new JCheckBox("Two-Phase Render (Storyboard Keyframe -> I2V)",
                configService != null ? configService.isTwoPhaseRenderingEnabled() : true);
        chkTwoPhase.setToolTipText("Renders starting keyframes first, purges VRAM, and then triggers video diffusion with visual feedback.");
        chkTwoPhase.setFont(UiKit.font(Font.PLAIN, 12));
        chkTwoPhase.setAlignmentX(Component.LEFT_ALIGNMENT);
        chkTwoPhase.addActionListener(e -> {
            if (configService != null) {
                configService.setTwoPhaseRenderingEnabled(chkTwoPhase.isSelected());
            }
        });
        add(chkTwoPhase);
        add(Box.createVerticalStrut(6));

        JPanel llmRow = new JPanel(new BorderLayout(6, 0));
        llmRow.setOpaque(false);
        llmRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        llmRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        JLabel lblLlm = new JLabel("Script LLM:");
        lblLlm.setFont(UiKit.font(Font.PLAIN, 11));
        cmbLocalLlm = new JComboBox<>(new String[]{
                "gemma-3-4b",
                "qwen-2.5-1.5b",
                "llama-3.2-3b",
                "phi-3.5-mini",
                "qwen-2.5-7b"
        });
        cmbLocalLlm.setFont(UiKit.font(Font.PLAIN, 12));
        if (configService != null && configService.getLocalLlmModel() != null) {
            cmbLocalLlm.setSelectedItem(configService.getLocalLlmModel());
        } else {
            cmbLocalLlm.setSelectedItem("gemma-3-4b");
        }
        cmbLocalLlm.addActionListener(e -> {
            if (configService != null) {
                configService.setLocalLlmModel(getSelectedLocalLlm());
            }
        });
        llmRow.add(lblLlm, BorderLayout.WEST);
        llmRow.add(cmbLocalLlm, BorderLayout.CENTER);
        add(llmRow);
        add(Box.createVerticalStrut(6));

        // 7. Audio Lip-Sync & Facial Animation
        chkLipSync = new JCheckBox("Audio Lip-Sync (Audio-Driven Head Animation)",
                configService != null ? configService.isAudioLipSyncEnabled() : false);
        chkLipSync.setToolTipText("Animates facial expressions and synchronizes lip movement to scene narration audio using LivePortrait, SadTalker, or Wav2Lip.");
        chkLipSync.setFont(UiKit.font(Font.PLAIN, 12));
        chkLipSync.setAlignmentX(Component.LEFT_ALIGNMENT);
        chkLipSync.addActionListener(e -> {
            if (configService != null) {
                configService.setAudioLipSyncEnabled(chkLipSync.isSelected());
            }
        });
        add(chkLipSync);
        add(Box.createVerticalStrut(4));

        JPanel lipSyncRow = new JPanel(new BorderLayout(6, 0));
        lipSyncRow.setOpaque(false);
        lipSyncRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        lipSyncRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        JLabel lblLipEngine = new JLabel("Lip-Sync Engine:");
        lblLipEngine.setFont(UiKit.font(Font.PLAIN, 11));
        cmbLipSyncEngine = new JComboBox<>(new String[]{"Auto", "LivePortrait", "SadTalker", "Wav2Lip"});
        cmbLipSyncEngine.setFont(UiKit.font(Font.PLAIN, 12));
        if (configService != null && configService.getLipSyncEngine() != null) {
            cmbLipSyncEngine.setSelectedItem(configService.getLipSyncEngine());
        }
        cmbLipSyncEngine.addActionListener(e -> {
            if (configService != null) {
                configService.setLipSyncEngine((String) cmbLipSyncEngine.getSelectedItem());
            }
        });
        lipSyncRow.add(lblLipEngine, BorderLayout.WEST);
        lipSyncRow.add(cmbLipSyncEngine, BorderLayout.CENTER);
        add(lipSyncRow);
        add(Box.createVerticalStrut(12));
        addQualityStageControls();
    }

    private JCheckBox qualityBaseCheck;
    private JCheckBox upscaleCheck;
    private JCheckBox interpolateCheck;
    private JCheckBox refineCheck;
    private JCheckBox faceRestoreCheck;
    private JComboBox<String> hardwareCombo;
    private JComboBox<String> upscaleModelCombo;

    private void addQualityStageControls() {
        JLabel header = new JLabel("Quality stages (local 16 GB)");
        header.putClientProperty("FlatLaf.styleClass", "h4");
        header.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(header);
        add(Box.createVerticalStrut(4));

        JLabel hint = new JLabel("<html>Base clip at 832×480 with FastWan 5B, then RealESRGAN x2, RIFE, and a low-denoise refine. Stages run one at a time so the GPU unloads between them.</html>");
        hint.setFont(UiKit.font(Font.PLAIN, 11));
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(hint);
        add(Box.createVerticalStrut(6));

        hardwareCombo = new JComboBox<>(new String[]{"16 GB GPU", "Under 12 GB", "CPU only"});
        upscaleModelCombo = new JComboBox<>(new String[]{VideoQualitySettings.REALESRGAN_X2, VideoQualitySettings.ULTRASHARP_4X});
        add(labeledCombo("Hardware", hardwareCombo));
        add(Box.createVerticalStrut(4));
        qualityBaseCheck = stageCheck("FastWan 5B base (recommended)", true);
        upscaleCheck = stageCheck("Spatial upscale", true);
        add(labeledCombo("Upscaler", upscaleModelCombo));
        add(Box.createVerticalStrut(4));
        interpolateCheck = stageCheck("RIFE frame interpolation", true);
        refineCheck = stageCheck("Refine pass (detail, denoise, temporal consistency)", true);
        faceRestoreCheck = stageCheck("Face restore (CodeFormer, off for wide shots)", false);

        Runnable publish = this::publishQualitySettings;
        hardwareCombo.addActionListener(e -> publish.run());
        upscaleModelCombo.addActionListener(e -> publish.run());
        publish.run();
    }

    private JCheckBox stageCheck(String label, boolean selected) {
        JCheckBox box = new JCheckBox(label, selected);
        box.setFont(UiKit.font(Font.PLAIN, 12));
        box.setAlignmentX(Component.LEFT_ALIGNMENT);
        box.addActionListener(e -> publishQualitySettings());
        add(box);
        return box;
    }

    private JPanel labeledCombo(String label, JComboBox<String> combo) {
        JPanel row = new JPanel(new BorderLayout(6, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        JLabel lbl = new JLabel(label);
        lbl.setFont(UiKit.font(Font.PLAIN, 11));
        combo.setFont(UiKit.font(Font.PLAIN, 12));
        row.add(lbl, BorderLayout.WEST);
        row.add(combo, BorderLayout.CENTER);
        return row;
    }

    private void publishQualitySettings() {
        VideoHardwareTier tier = switch (hardwareCombo.getSelectedIndex()) {
            case 1 -> VideoHardwareTier.LOW_VRAM;
            case 2 -> VideoHardwareTier.CPU_ONLY;
            default -> VideoHardwareTier.STANDARD_16GB;
        };
        VideoQualitySettings base = switch (tier) {
            case LOW_VRAM -> VideoQualitySettings.lowVram();
            case CPU_ONLY -> VideoQualitySettings.cpuOnly();
            case STANDARD_16GB -> VideoQualitySettings.standard16Gb();
        };
        boolean upscale = upscaleCheck.isSelected() && tier != VideoHardwareTier.CPU_ONLY;
        boolean interpolate = interpolateCheck.isSelected() && tier != VideoHardwareTier.CPU_ONLY;
        boolean refine = refineCheck.isSelected() && tier == VideoHardwareTier.STANDARD_16GB;
        VideoQualitySettings settings = new VideoQualitySettings(
                tier,
                qualityBaseCheck.isSelected(),
                upscale,
                interpolate,
                refine,
                faceRestoreCheck.isSelected(),
                (String) upscaleModelCombo.getSelectedItem(),
                2,
                base.refineDenoise(),
                base.masterSeed());
        VideoQualitySettingsHolder.set(settings);
    }


    private JPanel createSpinnerPanel(String label, JSpinner spinner) {
        JPanel panel = new JPanel(new BorderLayout(0, 2));
        panel.setOpaque(false);
        JLabel lbl = new JLabel(label);
        lbl.setFont(UiKit.font(Font.PLAIN, 11));
        if (spinner.getEditor() instanceof JSpinner.NumberEditor ne) {
            ne.getFormat().setGroupingUsed(false);
        }
        panel.add(lbl, BorderLayout.NORTH);
        panel.add(spinner, BorderLayout.CENTER);
        return panel;
    }

    /** @return the video width spinner */
    public JSpinner getVideoWidthSpinner() { return videoWidthSpinner; }

    /** @return the video height spinner */
    public JSpinner getVideoHeightSpinner() { return videoHeightSpinner; }

    /** @return the video duration spinner */
    public JSpinner getVideoDurationSpinner() { return videoDurationSpinner; }

    /** @return the video steps spinner */
    public JSpinner getVideoStepsSpinner() { return videoStepsSpinner; }

    /** @return the video CFG scale spinner */
    public JSpinner getVideoCfgSpinner() { return videoCfgSpinner; }

    /** @return the motion bucket spinner */
    public JSpinner getVideoMotionSpinner() { return videoMotionSpinner; }

    /** @return the video width value */
    public int getVideoWidth() { return ((Number) videoWidthSpinner.getValue()).intValue(); }

    /** @return the video height value */
    public int getVideoHeight() { return ((Number) videoHeightSpinner.getValue()).intValue(); }

    /** @return the video duration value */
    public int getVideoDuration() { return ((Number) videoDurationSpinner.getValue()).intValue(); }

    /** @return the video steps value */
    public int getVideoSteps() { return ((Number) videoStepsSpinner.getValue()).intValue(); }

    /** @return the CFG scale value */
    public double getVideoCfg() { return ((Number) videoCfgSpinner.getValue()).doubleValue(); }

    /** @return the motion bucket value */
    public int getVideoMotion() { return ((Number) videoMotionSpinner.getValue()).intValue(); }

    /** @return the audio lip-sync checkbox */
    public JCheckBox getChkLipSync() { return chkLipSync; }

    /** @return the lip-sync engine combobox */
    public JComboBox<String> getCmbLipSyncEngine() { return cmbLipSyncEngine; }

    /** @return true if lip sync is checked */
    public boolean isLipSyncSelected() { return chkLipSync.isSelected(); }

    /** @return selected lip sync engine identifier */
    public String getSelectedLipSyncEngine() { return (String) cmbLipSyncEngine.getSelectedItem(); }

    /** @return the local script LLM combo box component */
    /** @return the resolution preset combo box */
    public JComboBox<String> getCmbResolution() { return cmbResolution; }

    /**
     * Applies the optimal native TikTok / Reels 9:16 vertical video preset (720x1280, 4s, CFG 3.5, Two-Phase on).
     */
    public void applyTikTok916Preset() {
        if (cmbResolution != null) {
            cmbResolution.setSelectedIndex(1); // TikTok / Reels 9:16 (720x1280) - Vertical HD
        }
        if (videoDurationSpinner != null) {
            videoDurationSpinner.setValue(4);
        }
        if (videoCfgSpinner != null) {
            videoCfgSpinner.setValue(3.5);
        }
        if (chkTwoPhase != null) {
            chkTwoPhase.setSelected(true);
            if (configService != null) {
                configService.setTwoPhaseRenderingEnabled(true);
            }
        }
    }

    /**
     * Applies the optimal native 16:9 widescreen landscape video preset (1280x720, 5s, CFG 3.5, Two-Phase on).
     */
    public void applyWidescreenPreset() {
        if (cmbResolution != null) {
            cmbResolution.setSelectedIndex(0); // 720p HD 16:9 (1280x720) - Landscape Recommended
        }
        if (videoDurationSpinner != null) {
            videoDurationSpinner.setValue(5);
        }
        if (videoCfgSpinner != null) {
            videoCfgSpinner.setValue(3.5);
        }
        if (chkTwoPhase != null) {
            chkTwoPhase.setSelected(true);
            if (configService != null) {
                configService.setTwoPhaseRenderingEnabled(true);
            }
        }
    }

    private void syncResolutionFromSpinners() {
        int w = getVideoWidth();
        int h = getVideoHeight();
        int targetIdx = resolutionRegistry.findIndex(w, h);
        if (cmbResolution.getSelectedIndex() != targetIdx) {
            cmbResolution.setSelectedIndex(targetIdx);
        }
    }

    /**
     * @return the video resolution registry
     */
    public VideoResolutionRegistry getResolutionRegistry() {
        return resolutionRegistry;
    }

    /**
     * @return the currently selected VideoResolutionPreset
     */
    public VideoResolutionPreset getSelectedResolutionPreset() {
        int idx = cmbResolution.getSelectedIndex();
        if (idx >= 0 && idx < resolutionRegistry.getAllPresets().size()) {
            return resolutionRegistry.getAllPresets().get(idx);
        }
        return VideoResolutionPreset.CUSTOM;
    }

    public JComboBox<String> getCmbLocalLlm() { return cmbLocalLlm; }

    /** @return the selected script LLM model identifier (e.g. 'gemma-3-4b') */
    public String getSelectedLocalLlm() {
        Object item = cmbLocalLlm != null ? cmbLocalLlm.getSelectedItem() : null;
        return item != null ? item.toString() : "gemma-3-4b";
    }

    /**
     * Sets the active script LLM selection in the combo box.
     *
     * @param model model identifier
     */
    public void setSelectedLocalLlm(String model) {
        if (cmbLocalLlm != null && model != null) {
            cmbLocalLlm.setSelectedItem(model);
        }
    }

    /**
     * Re-applies the active theme to this panel. The fine-tune dialog reuses
     * this panel, which is built once at construction time; after a
     * dark/light switch its label colors would otherwise stay stale
     * (near-white labels on a light background or vice versa). Called when
     * the fine-tune dialog opens, before it is shown.
     */
    public void refreshTheme() {
        refreshThemeRecursive(this);
        SwingUtilities.updateComponentTreeUI(this);
    }

    private static void refreshThemeRecursive(JComponent root) {
        if (root instanceof JLabel) {
            ((JLabel) root).setForeground(ThemeManager.getTextColor());
        }
        if (root instanceof JSpinner || root instanceof JComboBox<?>) {
            root.setBackground(null);
        }
        if (root instanceof Container) {
            for (Component child : ((Container) root).getComponents()) {
                if (child instanceof JComponent) {
                    refreshThemeRecursive((JComponent) child);
                }
            }
        }
    }
}
