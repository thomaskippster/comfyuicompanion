package de.tki.comfyuicompanion.ui;

import de.tki.comfyuicompanion.domain.image.ImageResolutionPreset;
import de.tki.comfyuicompanion.domain.image.ImageResolutionRegistry;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;

/**
 * UI panel containing dimension, batching, sampler, and scheduler controls for Prompt Lab.
 */
public class PromptLabParametersPanel extends JPanel {

    private final JComboBox<ImageResolutionPreset> promptResolutionCombo;
    private final JSpinner promptWidthSpinner;
    private final JSpinner promptHeightSpinner;
    private final JSpinner promptBatchSizeSpinner;
    private final JSpinner promptStepsSpinner;
    private final JSpinner promptCfgSpinner;
    private final JSpinner promptDenoiseSpinner;
    private final JComboBox<String> promptSamplerCombo;
    private final JComboBox<String> promptSchedulerCombo;
    private boolean isUpdatingDimensions = false;

    /**
     * Constructs a new PromptLabParametersPanel and initializes parameter controls.
     */
    public PromptLabParametersPanel() {
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);

        // Image Dimensions & Batch Size
        JLabel lblDimensions = new JLabel("Output Dimensions & Batching");
        lblDimensions.putClientProperty("FlatLaf.styleClass", "h4");
        lblDimensions.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        add(lblDimensions);
        add(Box.createVerticalStrut(5));

        JPanel presetPanel = new JPanel(new BorderLayout(0, 2));
        presetPanel.setOpaque(false);
        presetPanel.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        presetPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 45));

        JLabel lblPreset = new JLabel("Resolution & Aspect Ratio");
        lblPreset.setFont(UiKit.font(Font.PLAIN, 11));
        presetPanel.add(lblPreset, BorderLayout.NORTH);

        promptResolutionCombo = new JComboBox<>(ImageResolutionRegistry.getInstance().getAllPresets().toArray(new ImageResolutionPreset[0]));
        promptResolutionCombo.setFont(UiKit.font(Font.PLAIN, 12));
        promptResolutionCombo.setSelectedItem(ImageResolutionPreset.SQUARE_1024);
        promptResolutionCombo.setToolTipText("Select recommended resolution or choose Custom to manually adjust dimensions.");
        presetPanel.add(promptResolutionCombo, BorderLayout.CENTER);

        add(presetPanel);
        add(Box.createVerticalStrut(6));

        JPanel sizeRow = new JPanel(new GridLayout(1, 3, 8, 0));
        sizeRow.setOpaque(false);
        sizeRow.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        sizeRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));

        JPanel widthPanel = new JPanel(new BorderLayout(0, 2));
        widthPanel.setOpaque(false);
        JLabel lblWidth = new JLabel("Width");
        lblWidth.setFont(UiKit.font(Font.PLAIN, 11));
        promptWidthSpinner = new JSpinner(new SpinnerNumberModel(1024, 64, 4096, 64));
        if (promptWidthSpinner.getEditor() instanceof JSpinner.NumberEditor ne) ne.getFormat().setGroupingUsed(false);
        widthPanel.add(lblWidth, BorderLayout.NORTH);
        widthPanel.add(promptWidthSpinner, BorderLayout.CENTER);

        JPanel heightPanel = new JPanel(new BorderLayout(0, 2));
        heightPanel.setOpaque(false);
        JLabel lblHeight = new JLabel("Height");
        lblHeight.setFont(UiKit.font(Font.PLAIN, 11));
        promptHeightSpinner = new JSpinner(new SpinnerNumberModel(1024, 64, 4096, 64));
        if (promptHeightSpinner.getEditor() instanceof JSpinner.NumberEditor ne) ne.getFormat().setGroupingUsed(false);
        heightPanel.add(lblHeight, BorderLayout.NORTH);
        heightPanel.add(promptHeightSpinner, BorderLayout.CENTER);

        JPanel batchPanel = new JPanel(new BorderLayout(0, 2));
        batchPanel.setOpaque(false);
        JLabel lblBatch = new JLabel("Batch Size");
        lblBatch.setFont(UiKit.font(Font.PLAIN, 11));
        promptBatchSizeSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 16, 1));
        if (promptBatchSizeSpinner.getEditor() instanceof JSpinner.NumberEditor ne) ne.getFormat().setGroupingUsed(false);
        batchPanel.add(lblBatch, BorderLayout.NORTH);
        batchPanel.add(promptBatchSizeSpinner, BorderLayout.CENTER);

        sizeRow.add(widthPanel);
        sizeRow.add(heightPanel);
        sizeRow.add(batchPanel);
        add(sizeRow);
        add(Box.createVerticalStrut(15));

        // Bi-directional synchronization between preset dropdown and dimension spinners
        promptResolutionCombo.addActionListener(e -> {
            if (isUpdatingDimensions) return;
            ImageResolutionPreset selected = (ImageResolutionPreset) promptResolutionCombo.getSelectedItem();
            if (selected != null && selected.width() > 0 && selected.height() > 0) {
                isUpdatingDimensions = true;
                try {
                    promptWidthSpinner.setValue(selected.width());
                    promptHeightSpinner.setValue(selected.height());
                } finally {
                    isUpdatingDimensions = false;
                }
            }
        });

        javax.swing.event.ChangeListener dimensionListener = e -> {
            if (isUpdatingDimensions) return;
            int w = ((Number) promptWidthSpinner.getValue()).intValue();
            int h = ((Number) promptHeightSpinner.getValue()).intValue();
            ImageResolutionPreset matching = ImageResolutionRegistry.getInstance().findMatching(w, h);
            if (promptResolutionCombo.getSelectedItem() != matching) {
                isUpdatingDimensions = true;
                try {
                    promptResolutionCombo.setSelectedItem(matching);
                } finally {
                    isUpdatingDimensions = false;
                }
            }
        };
        promptWidthSpinner.addChangeListener(dimensionListener);
        promptHeightSpinner.addChangeListener(dimensionListener);

        JButton fineTune = new JButton("Fine-tune…");
        fineTune.setToolTipText("Steps, CFG, denoise, sampler, and scheduler. The selected preset already fills these in.");
        fineTune.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        fineTune.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        add(fineTune);
        add(Box.createVerticalStrut(6));

        JPanel samplerBlock = new JPanel();
        samplerBlock.setLayout(new BoxLayout(samplerBlock, BoxLayout.Y_AXIS));
        samplerBlock.setOpaque(false);
        samplerBlock.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        samplerBlock.setVisible(false);
        fineTune.addActionListener(e -> openFineTuneDialog(samplerBlock));

        JLabel lblSampler = new JLabel("Generation & Sampling Parameters");
        lblSampler.putClientProperty("FlatLaf.styleClass", "h4");
        lblSampler.setForeground(ThemeManager.getTextColor());
        lblSampler.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        samplerBlock.add(lblSampler);
        samplerBlock.add(Box.createVerticalStrut(5));

        JPanel samplerRow1 = new JPanel(new GridLayout(1, 3, 8, 0));
        samplerRow1.setOpaque(false);
        samplerRow1.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        samplerRow1.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));

        JPanel stepsPanel = new JPanel(new BorderLayout(0, 2));
        stepsPanel.setOpaque(false);
        JLabel lblSteps = new JLabel("Steps");
        lblSteps.setFont(UiKit.font(Font.PLAIN, 11));
        lblSteps.setForeground(ThemeManager.getTextColor());
        promptStepsSpinner = new JSpinner(new SpinnerNumberModel(20, 1, 100, 1));
        if (promptStepsSpinner.getEditor() instanceof JSpinner.NumberEditor ne) ne.getFormat().setGroupingUsed(false);
        stepsPanel.add(lblSteps, BorderLayout.NORTH);
        stepsPanel.add(promptStepsSpinner, BorderLayout.CENTER);

        JPanel cfgPanel = new JPanel(new BorderLayout(0, 2));
        cfgPanel.setOpaque(false);
        JLabel lblCfg = new JLabel("CFG Scale");
        lblCfg.setFont(UiKit.font(Font.PLAIN, 11));
        lblCfg.setForeground(ThemeManager.getTextColor());
        promptCfgSpinner = new JSpinner(new SpinnerNumberModel(8.0, 0.0, 30.0, 0.5));
        if (promptCfgSpinner.getEditor() instanceof JSpinner.NumberEditor ne) ne.getFormat().setGroupingUsed(false);
        cfgPanel.add(lblCfg, BorderLayout.NORTH);
        cfgPanel.add(promptCfgSpinner, BorderLayout.CENTER);

        JPanel denoisePanel = new JPanel(new BorderLayout(0, 2));
        denoisePanel.setOpaque(false);
        JLabel lblDenoise = new JLabel("Denoise");
        lblDenoise.setFont(UiKit.font(Font.PLAIN, 11));
        lblDenoise.setForeground(ThemeManager.getTextColor());
        promptDenoiseSpinner = new JSpinner(new SpinnerNumberModel(1.0, 0.0, 1.0, 0.05));
        if (promptDenoiseSpinner.getEditor() instanceof JSpinner.NumberEditor ne) ne.getFormat().setGroupingUsed(false);
        denoisePanel.add(lblDenoise, BorderLayout.NORTH);
        denoisePanel.add(promptDenoiseSpinner, BorderLayout.CENTER);

        samplerRow1.add(stepsPanel);
        samplerRow1.add(cfgPanel);
        samplerRow1.add(denoisePanel);
        samplerBlock.add(samplerRow1);
        samplerBlock.add(Box.createVerticalStrut(8));

        JPanel samplerRow2 = new JPanel(new GridLayout(1, 2, 8, 0));
        samplerRow2.setOpaque(false);
        samplerRow2.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        samplerRow2.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));

        JPanel samplerNamePanel = new JPanel(new BorderLayout(0, 2));
        samplerNamePanel.setOpaque(false);
        JLabel lblSamplerName = new JLabel("Sampler Name");
        lblSamplerName.setFont(UiKit.font(Font.PLAIN, 11));
        lblSamplerName.setForeground(ThemeManager.getTextColor());
        promptSamplerCombo = new JComboBox<>(new String[]{
                "Auto", "euler", "euler_ancestral", "heun", "heunpp2", "dpmpp_2m",
                "dpmpp_sde", "dpmpp_2m_sde", "dpmpp_3m_sde", "ddim", "uni_pc", "lcm", "res_multistep"
        });
        samplerNamePanel.add(lblSamplerName, BorderLayout.NORTH);
        samplerNamePanel.add(promptSamplerCombo, BorderLayout.CENTER);

        JPanel schedulerPanel = new JPanel(new BorderLayout(0, 2));
        schedulerPanel.setOpaque(false);
        JLabel lblScheduler = new JLabel("Scheduler");
        lblScheduler.setFont(UiKit.font(Font.PLAIN, 11));
        lblScheduler.setForeground(ThemeManager.getTextColor());
        promptSchedulerCombo = new JComboBox<>(new String[]{
                "Auto", "normal", "karras", "exponential", "sgm_uniform", "simple", "ddim_uniform", "beta"
        });
        schedulerPanel.add(lblScheduler, BorderLayout.NORTH);
        schedulerPanel.add(promptSchedulerCombo, BorderLayout.CENTER);

        samplerRow2.add(samplerNamePanel);
        samplerRow2.add(schedulerPanel);
        samplerBlock.add(samplerRow2);
        add(Box.createVerticalGlue());
    }

    private void openFineTuneDialog(JPanel samplerBlock) {
        samplerBlock.setVisible(true);
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner, "Sampling", java.awt.Dialog.ModalityType.MODELESS);
        dialog.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        JPanel content = new JPanel(new BorderLayout(12, 12));
        content.setBackground(ThemeManager.getCardBackgroundColor());
        content.setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 16, 16, 16));
        content.add(samplerBlock, BorderLayout.CENTER);
        JButton done = new JButton("Done");
        done.addActionListener(e -> dialog.dispose());
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        south.setOpaque(false);
        south.add(done);
        content.add(south, BorderLayout.SOUTH);
        dialog.setContentPane(content);
        // samplerBlock was built once at panel-construction time, so its
        // explicit label foregrounds may belong to the other theme. Re-apply
        // the current mode's colors right before showing the dialog.
        refreshSamplerBlockTheme(samplerBlock);
        SwingUtilities.updateComponentTreeUI(samplerBlock);
        UiKit.fitDialog(dialog, 560, 240);
        dialog.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                samplerBlock.setVisible(false);
            }
        });
        dialog.setVisible(true);
    }

    /**
     * Re-applies the current theme's text color to every label in the given
     * subtree and clears explicit backgrounds on spinners/combos so they fall
     * back to the active LookAndFeel defaults. Called when the Fine-tune
     * dialog opens, because the block is built once and its colors may be
     * stale after a dark/light switch.
     */
    static void refreshSamplerBlockTheme(JComponent root) {
        if (root instanceof JLabel) {
            ((JLabel) root).setForeground(ThemeManager.getTextColor());
        }
        if (root instanceof JSpinner || root instanceof JComboBox<?>) {
            root.setBackground(null);
        }
        if (root instanceof Container) {
            for (Component child : ((Container) root).getComponents()) {
                if (child instanceof JComponent) {
                    refreshSamplerBlockTheme((JComponent) child);
                }
            }
        }
    }

    /**
     * Attaches a change listener callback to all spinners and combo boxes.
     *
     * @param onUpdate change listener callback
     */
    public void attachChangeListener(Runnable onUpdate) {
        if (onUpdate == null) return;
        promptResolutionCombo.addActionListener(e -> onUpdate.run());
        promptWidthSpinner.addChangeListener(e -> onUpdate.run());
        promptHeightSpinner.addChangeListener(e -> onUpdate.run());
        promptBatchSizeSpinner.addChangeListener(e -> onUpdate.run());
        promptStepsSpinner.addChangeListener(e -> onUpdate.run());
        promptCfgSpinner.addChangeListener(e -> onUpdate.run());
        promptDenoiseSpinner.addChangeListener(e -> onUpdate.run());
        promptSamplerCombo.addActionListener(e -> onUpdate.run());
        promptSchedulerCombo.addActionListener(e -> onUpdate.run());
    }

    public JComboBox<ImageResolutionPreset> getResolutionPresetCombo() { return promptResolutionCombo; }
    public JSpinner getWidthSpinner() { return promptWidthSpinner; }
    public JSpinner getHeightSpinner() { return promptHeightSpinner; }
    public JSpinner getBatchSizeSpinner() { return promptBatchSizeSpinner; }
    public JSpinner getStepsSpinner() { return promptStepsSpinner; }
    public JSpinner getCfgSpinner() { return promptCfgSpinner; }
    public JSpinner getDenoiseSpinner() { return promptDenoiseSpinner; }
    public JComboBox<String> getSamplerCombo() { return promptSamplerCombo; }
    public JComboBox<String> getSchedulerCombo() { return promptSchedulerCombo; }
}
