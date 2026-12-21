package de.tki.comfyuicompanion.ui.video;

import de.tki.comfyuicompanion.service.impl.ConfigService;
import de.tki.comfyuicompanion.service.pipeline.production.ConceptOutline;
import de.tki.comfyuicompanion.service.pipeline.production.ModelRoutingAdvisor;
import de.tki.comfyuicompanion.service.pipeline.production.ProductionChoices;
import de.tki.comfyuicompanion.service.pipeline.production.ProductionEnvironment;
import de.tki.comfyuicompanion.service.pipeline.production.ProductionPipelinePreset;
import de.tki.comfyuicompanion.service.pipeline.production.ProductionPreflight;
import de.tki.comfyuicompanion.service.pipeline.production.ReferencePacingGuide;
import de.tki.comfyuicompanion.service.pipeline.strategy.VideoModelStrategyRegistry;
import de.tki.comfyuicompanion.service.pipeline.strategy.Wan22VideoStrategy;
import de.tki.comfyuicompanion.ui.CardPanel;
import de.tki.comfyuicompanion.ui.ThemeManager;
import de.tki.comfyuicompanion.ui.UiKit;
import de.tki.comfyuicompanion.ui.dialog.RecentGenerationsAssetPickerDialog;
import de.tki.comfyuicompanion.ui.icons.AppIcon;
import de.tki.comfyuicompanion.ui.icons.SvgIconFactory;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.text.JTextComponent;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.io.File;
import java.util.function.Consumer;

/**
 * Left configuration panel for Video Architect.
 * Encapsulates model selection, hardware profile indicators, generation parameters,
 * script prompt input, consistency start images, and autonomous autopilot triggers.
 */
public class VideoArchitectConfigPanel extends CardPanel {

    private final ConfigService configService;
    private final VideoArchitectPresetCoordinator presetCoordinator;
    private final Consumer<String> consoleLogger;

    private JLabel hardwareProfileBadge;
    private JButton btnReapplyHwPreset;
    private JComboBox<String> videoModelCombo;
    private JButton btnRefreshModels;
    private JLabel videoPresetLabel;
    private JLabel recipeLabel;
    private JCheckBox fineTuneBox;
    private JComboBox<ProductionPipelinePreset> productionCombo;
    private JCheckBox resumeRunBox;
    private JLabel preflightLabel;
    private JTextField referenceClipField;
    private JButton referenceBrowse;
    private JTextArea conceptPreview;
    private JPanel reviewDrawer;
    private JTextArea promptSubjectField;
    private JTextField actorAnchorField;
    private JButton btnSuggestSubject;
    private JTextField speakerImageField;
    private JButton browseSpeaker;
    private JButton clearSpeaker;
    private final VideoSamplingParamsPanel samplingParamsPanel;
    private JButton btnAutoPilot;

    private final VideoModelStrategyRegistry strategyRegistry;

    /**
     * Constructs a new VideoArchitectConfigPanel.
     *
     * @param configService      the configuration service for managing speaker image settings
     * @param presetCoordinator the coordinator for hardware and model presets
     * @param consoleLogger     consumer for logging status messages to the console
     */
    public VideoArchitectConfigPanel(ConfigService configService,
                                     VideoArchitectPresetCoordinator presetCoordinator,
                                     Consumer<String> consoleLogger) {
        this(configService, presetCoordinator, consoleLogger, null);
    }

    /**
     * Constructs a new VideoArchitectConfigPanel with explicit VideoModelStrategyRegistry.
     *
     * @param configService      the configuration service for managing speaker image settings
     * @param presetCoordinator the coordinator for hardware and model presets
     * @param consoleLogger     consumer for logging status messages to the console
     * @param strategyRegistry  registry providing dynamic video model strategies
     */
    public VideoArchitectConfigPanel(ConfigService configService,
                                     VideoArchitectPresetCoordinator presetCoordinator,
                                     Consumer<String> consoleLogger,
                                     VideoModelStrategyRegistry strategyRegistry) {
        this.configService = configService;
        this.presetCoordinator = presetCoordinator;
        this.consoleLogger = consoleLogger != null ? consoleLogger : msg -> {};
        this.strategyRegistry = strategyRegistry;
        this.samplingParamsPanel = new VideoSamplingParamsPanel(configService);
        initUI();
    }

    private void initUI() {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        Font subLabelFont = new Font("SansSerif", Font.PLAIN, 12);

        // 0. Hardware Detection & Profile Banner
        JPanel hwHeaderRow = new JPanel(new BorderLayout(6, 0));
        hwHeaderRow.setOpaque(false);
        hwHeaderRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        hwHeaderRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));

        hardwareProfileBadge = new JLabel("⚡ Hardware: Detecting...", SwingConstants.LEFT);
        hardwareProfileBadge.setFont(new Font("SansSerif", Font.BOLD, 11));
        hardwareProfileBadge.setOpaque(true);
        hardwareProfileBadge.setBackground(new Color(59, 130, 246, 30));
        hardwareProfileBadge.setForeground(new Color(59, 130, 246));
        hardwareProfileBadge.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(59, 130, 246, 90), 1, true),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)
        ));
        hwHeaderRow.add(hardwareProfileBadge, BorderLayout.CENTER);

        btnReapplyHwPreset = new JButton(SvgIconFactory.get(AppIcon.SUGGEST, 12));
        btnReapplyHwPreset.setToolTipText("Apply hardware recommendations automatically");
        btnReapplyHwPreset.addActionListener(e -> applyHardwarePreset(true));
        hwHeaderRow.add(btnReapplyHwPreset, BorderLayout.EAST);

        add(hwHeaderRow);
        add(Box.createVerticalStrut(10));

        // 1. Blueprint / Video Model
        JLabel lblBlueprint = new JLabel("Blueprint / Video Model");
        lblBlueprint.putClientProperty("FlatLaf.styleClass", "h4");
        lblBlueprint.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(lblBlueprint);
        add(Box.createVerticalStrut(5));

        JPanel modelRow = new JPanel(new BorderLayout(5, 0));
        modelRow.setOpaque(false);
        modelRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        modelRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 35));

        String[] modelNames = (strategyRegistry != null && strategyRegistry.getDisplayNames().length > 0)
                ? strategyRegistry.getDisplayNames()
                : new String[]{
                "FastWan 5B (Wan 2.2 - 16GB VRAM)",
                "Text to Video (Wan 2.2)",
                "Text to Video (LTX-Video 0.9.5)",
                "Image to Video (Wan 2.1)",
                "Text to Video (Hunyuan Video 1.5)"
        };
        videoModelCombo = new JComboBox<>(modelNames);
        videoModelCombo.setFont(new Font("SansSerif", Font.PLAIN, 13));
        videoModelCombo.setSelectedItem(Wan22VideoStrategy.DISPLAY_NAME);
        videoModelCombo.addActionListener(e -> updateModelPreset());
        modelRow.add(videoModelCombo, BorderLayout.CENTER);

        btnRefreshModels = new JButton(SvgIconFactory.get(AppIcon.REFRESH));
        btnRefreshModels.setToolTipText("Refresh video models list from ComfyUI");
        btnRefreshModels.addActionListener(e -> {
            refreshModelStrategies();
            consoleLogger.accept("Refreshed video pipelines from ComfyUI.");
        });
        modelRow.add(btnRefreshModels, BorderLayout.EAST);

        add(modelRow);
        add(Box.createVerticalStrut(6));

        videoPresetLabel = new JLabel("Detected Preset: Wan 2.2 Cinematic Video (1280x720 | 16 fps, Safe VRAM)") {
            @Override
            public void updateUI() {
                super.updateUI();
                Color c = UIManager.getColor("PromptLab.presetForeground");
                if (c != null) setForeground(c);
            }
        };
        videoPresetLabel.setFont(new Font("SansSerif", Font.ITALIC | Font.BOLD, 12));
        Color pc = UIManager.getColor("PromptLab.presetForeground");
        if (pc != null) videoPresetLabel.setForeground(pc);
        videoPresetLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(videoPresetLabel);
        add(Box.createVerticalStrut(10));

        // Quick Preset Action Bar
        JPanel quickPresetRow = new JPanel(new GridLayout(1, 2, 6, 0));
        quickPresetRow.setOpaque(false);
        quickPresetRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        quickPresetRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));

        JButton btnQuickTikTok = new JButton("📱 TikTok 9:16", SvgIconFactory.get(AppIcon.VIDEO_ARCHITECT, 12));
        btnQuickTikTok.setFont(new Font("SansSerif", Font.PLAIN, 11));
        btnQuickTikTok.setToolTipText("Auto-configures 720x1280 (9:16 vertical), 4s duration, CFG 3.5, and Two-Phase Flux->Wan 2.1 rendering.");
        btnQuickTikTok.addActionListener(e -> {
            samplingParamsPanel.applyTikTok916Preset();
            refreshRecipe();
            consoleLogger.accept("📱 Configured 1-Click TikTok / Reels 9:16 preset (720x1280 | 4s | 2-Phase Flux->Wan 2.1 active).");
        });

        JButton btnQuickCinema = new JButton("🎬 Cinema 16:9", SvgIconFactory.get(AppIcon.GALLERY, 12));
        btnQuickCinema.setFont(new Font("SansSerif", Font.PLAIN, 11));
        btnQuickCinema.setToolTipText("Auto-configures 1280x720 (16:9 widescreen), 5s duration, CFG 3.5, and Two-Phase Flux->Wan 2.1 rendering.");
        btnQuickCinema.addActionListener(e -> {
            samplingParamsPanel.applyWidescreenPreset();
            refreshRecipe();
            consoleLogger.accept("🎬 Configured 1-Click Cinematic 16:9 preset (1280x720 | 5s | 2-Phase Flux->Wan 2.1 active).");
        });

        quickPresetRow.add(btnQuickTikTok);
        quickPresetRow.add(btnQuickCinema);
        add(quickPresetRow);
        add(Box.createVerticalStrut(12));

        JLabel productionLabel = new JLabel("Production");
        productionLabel.putClientProperty("FlatLaf.styleClass", "h4");
        productionLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(productionLabel);
        add(Box.createVerticalStrut(4));

        productionCombo = new JComboBox<>(ProductionPipelinePreset.values());
        productionCombo.setFont(new Font("SansSerif", Font.PLAIN, 13));
        productionCombo.setSelectedItem(ProductionPipelinePreset.CINEMATIC);
        productionCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
        productionCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        productionCombo.setToolTipText("Sets pacing, scene roles, narration and music mix, and the preflight estimate.");
        productionCombo.addActionListener(e -> {
            refreshPreflight();
            refreshPlanPreview();
        });
        add(productionCombo);
        add(Box.createVerticalStrut(4));

        resumeRunBox = new JCheckBox("Resume interrupted run", true);
        resumeRunBox.setFont(subLabelFont);
        resumeRunBox.setOpaque(false);
        resumeRunBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        resumeRunBox.setToolTipText("Continue the last saved manifest for this idea instead of rendering finished clips again.");
        add(resumeRunBox);
        add(Box.createVerticalStrut(4));

        preflightLabel = new JLabel(" ");
        preflightLabel.setFont(new Font("SansSerif", Font.PLAIN, 11));
        preflightLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(preflightLabel);
        add(Box.createVerticalStrut(12));

        // 2. Script / Concept
        JLabel lblPromptGroup = new JLabel("Script & Character Directing");
        lblPromptGroup.putClientProperty("FlatLaf.styleClass", "h4");
        lblPromptGroup.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(lblPromptGroup);
        add(Box.createVerticalStrut(6));

        JLabel lblActor = new JLabel("Consistent Protagonist / Actor Anchor (Optional)");
        lblActor.setFont(subLabelFont);
        lblActor.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(lblActor);
        add(Box.createVerticalStrut(4));

        actorAnchorField = new JTextField("");
        actorAnchorField.setFont(new Font("SansSerif", Font.PLAIN, 12));
        actorAnchorField.setToolTipText("Ensures character consistency across all scenes (e.g. 'young female astronaut in sleek white spacesuit with gold visor').");
        actorAnchorField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        actorAnchorField.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(actorAnchorField);
        add(Box.createVerticalStrut(8));

        JLabel lblSubject = new JLabel("Master Story Idea / Prompt");
        lblSubject.setFont(subLabelFont);
        lblSubject.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(lblSubject);
        add(Box.createVerticalStrut(4));

        JPanel subjectRow = new JPanel(new BorderLayout(8, 0));
        subjectRow.setOpaque(false);
        subjectRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        subjectRow.setPreferredSize(new Dimension(100, 96));
        subjectRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));

        promptSubjectField = new JTextArea("A rocket launch from a launch pad in the desert. People watching the launch from a train station.");
        promptSubjectField.setRows(4);
        promptSubjectField.setFont(new Font("SansSerif", Font.PLAIN, 13));
        promptSubjectField.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                refreshPreflight();
                refreshPlanPreview();
            }
        });
        JScrollPane storyScroll = UiKit.wrapWrappingText(promptSubjectField, 4);
        int storyHeight = storyScroll.getPreferredSize().height;
        subjectRow.setPreferredSize(new Dimension(100, storyHeight));
        subjectRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, storyHeight));
        subjectRow.add(storyScroll, BorderLayout.CENTER);

        btnSuggestSubject = new JButton("Deconstruct", SvgIconFactory.get(AppIcon.SUGGEST));
        btnSuggestSubject.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnSuggestSubject.putClientProperty("Button.background", ThemeManager.getAccentColor());
        btnSuggestSubject.putClientProperty("Button.foreground", Color.WHITE);
        btnSuggestSubject.setToolTipText("Deconstruct script idea into cinematic scenes using local AI (Gemma/Qwen) or rule-based parser.");
        JPanel deconstructWrap = new JPanel(new BorderLayout());
        deconstructWrap.setOpaque(false);
        deconstructWrap.add(btnSuggestSubject, BorderLayout.NORTH);
        subjectRow.add(deconstructWrap, BorderLayout.EAST);

        add(subjectRow);
        add(Box.createVerticalStrut(10));

        // 3. Consistency / Start Image
        initStartImageRow(subLabelFont);

        recipeLabel = new JLabel(" ");
        recipeLabel.setFont(new Font("SansSerif", Font.ITALIC, 12));
        recipeLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(recipeLabel);
        add(Box.createVerticalStrut(8));

        fineTuneBox = new JCheckBox("Fine tune");
        fineTuneBox.setFont(subLabelFont);
        fineTuneBox.setOpaque(false);
        fineTuneBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        fineTuneBox.setToolTipText("Resolution, steps, CFG, a reference clip, and the concept preview. The selected model already fills the sampler in.");
        fineTuneBox.addActionListener(e -> {
            boolean open = fineTuneBox.isSelected();
            samplingParamsPanel.setVisible(open);
            reviewDrawer.setVisible(open);
            if (open) {
                refreshPlanPreview();
            }
            revalidate();
            repaint();
        });
        add(fineTuneBox);
        add(Box.createVerticalStrut(6));

        samplingParamsPanel.setVisible(false);
        reviewDrawer = buildReviewDrawer(subLabelFont);
        reviewDrawer.setVisible(false);
        add(reviewDrawer);
        add(Box.createVerticalStrut(6));
        javax.swing.event.ChangeListener recipeListener = e -> refreshRecipe();
        samplingParamsPanel.getVideoWidthSpinner().addChangeListener(recipeListener);
        samplingParamsPanel.getVideoHeightSpinner().addChangeListener(recipeListener);
        samplingParamsPanel.getVideoDurationSpinner().addChangeListener(recipeListener);
        samplingParamsPanel.getVideoStepsSpinner().addChangeListener(recipeListener);
        samplingParamsPanel.getVideoCfgSpinner().addChangeListener(recipeListener);
        add(samplingParamsPanel);
        add(Box.createVerticalStrut(18));
        refreshRecipe();
        refreshPreflight();
        refreshPlanPreview();

        // 6. Autonomous Action
        btnAutoPilot = new JButton("Agent: Auto-Pilot (End-to-End)", SvgIconFactory.get(AppIcon.AGENT));
        btnAutoPilot.setFont(new Font("SansSerif", Font.BOLD, 13));
        btnAutoPilot.putClientProperty("Button.background", new Color(255, 204, 0));
        btnAutoPilot.putClientProperty("Button.foreground", Color.BLACK);
        btnAutoPilot.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnAutoPilot.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        btnAutoPilot.setToolTipText("Deconstruct script, generate narration TTS, render ComfyUI scene videos, and stitch into master_export.mp4 automatically.");
        add(btnAutoPilot);

        add(Box.createVerticalGlue());
    }

    private void initStartImageRow(Font subLabelFont) {
        JLabel lblStartImage = new JLabel("Start Image (Consistency)");
        lblStartImage.setFont(subLabelFont);
        lblStartImage.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(lblStartImage);
        add(Box.createVerticalStrut(4));

        JPanel speakerRow = new JPanel(new BorderLayout(6, 0));
        speakerRow.setOpaque(false);
        speakerRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        speakerRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));

        speakerImageField = new JTextField("");
        speakerImageField.setFont(new Font("SansSerif", Font.PLAIN, 12));
        speakerRow.add(speakerImageField, BorderLayout.CENTER);

        JPanel speakerBtnGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        speakerBtnGroup.setOpaque(false);

        JButton pickGalleryBtn = new JButton("✨ Gallery...", SvgIconFactory.get(AppIcon.GALLERY, 12));
        pickGalleryBtn.setFont(new Font("SansSerif", Font.PLAIN, 11));
        pickGalleryBtn.setToolTipText("Select image from recent ComfyUI outputs");
        pickGalleryBtn.addActionListener(e -> onPickFromGallery());

        browseSpeaker = new JButton("Browse...");
        browseSpeaker.setFont(new Font("SansSerif", Font.PLAIN, 11));
        browseSpeaker.addActionListener(e -> onBrowseSpeakerImage());

        clearSpeaker = new JButton(SvgIconFactory.get(AppIcon.CLOSE, 12));
        clearSpeaker.setToolTipText("Clear Start Image (Pure Text-to-Video)");
        clearSpeaker.addActionListener(e -> onClearSpeakerImage());

        speakerBtnGroup.add(pickGalleryBtn);
        speakerBtnGroup.add(browseSpeaker);
        speakerBtnGroup.add(clearSpeaker);
        speakerRow.add(speakerBtnGroup, BorderLayout.EAST);
        add(speakerRow);
        add(Box.createVerticalStrut(16));
    }

    private void onPickFromGallery() {
        Window owner = SwingUtilities.getWindowAncestor(this);
        RecentGenerationsAssetPickerDialog dlg = new RecentGenerationsAssetPickerDialog(owner, configService, "Select Start Image from Output Gallery");
        dlg.setVisible(true);
        File selected = dlg.getSelectedFile();
        if (selected != null) {
            speakerImageField.setText(selected.getAbsolutePath());
            if (configService != null) {
                configService.setSpeakerImagePath(selected.getAbsolutePath());
            }
        }
    }

    private void onBrowseSpeakerImage() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Select Start Image");
        chooser.setFileFilter(new FileNameExtensionFilter("Images", "png", "jpg", "jpeg", "webp"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File f = chooser.getSelectedFile();
            speakerImageField.setText(f.getAbsolutePath());
            if (configService != null) {
                configService.setSpeakerImagePath(f.getAbsolutePath());
            }
        }
    }

    private void onClearSpeakerImage() {
        speakerImageField.setText("");
        if (configService != null) {
            configService.setSpeakerImagePath("");
        }
    }

    /**
     * Applies the recommended hardware-specific preset for the current GPU capabilities.
     *
     * @param logMessage true to print a confirmation log to the UI console, false otherwise
     */
    public void applyHardwarePreset(boolean logMessage) {
        if (presetCoordinator != null) {
            presetCoordinator.applyHardwarePreset(logMessage, hardwareProfileBadge, videoModelCombo,
                    samplingParamsPanel.getVideoWidthSpinner(), samplingParamsPanel.getVideoHeightSpinner(),
                    samplingParamsPanel.getVideoStepsSpinner(), samplingParamsPanel.getVideoCfgSpinner(),
                    videoPresetLabel, consoleLogger, samplingParamsPanel.getVideoDurationSpinner(), configService);
            refreshRecipe();
        }
    }

    /**
     * Updates model presets and spinner default values based on selected video model.
     */
    public void updateModelPreset() {
        if (presetCoordinator != null) {
            String selected = (String) videoModelCombo.getSelectedItem();
            presetCoordinator.updateModelPreset(selected, videoPresetLabel,
                    samplingParamsPanel.getVideoWidthSpinner(), samplingParamsPanel.getVideoHeightSpinner(),
                    samplingParamsPanel.getVideoStepsSpinner(), samplingParamsPanel.getVideoCfgSpinner(),
                    consoleLogger, samplingParamsPanel.getVideoDurationSpinner());
            refreshRecipe();
        }
    }

    private void refreshRecipe() {
        if (recipeLabel == null || samplingParamsPanel == null) {
            return;
        }
        double cfg = samplingParamsPanel.getVideoCfg();
        String cfgText = Math.abs(cfg - Math.rint(cfg)) < 0.05
                ? String.format("%.0f", cfg)
                : String.format("%.1f", cfg);
        recipeLabel.setText(samplingParamsPanel.getVideoWidth() + "×" + samplingParamsPanel.getVideoHeight()
                + " · " + samplingParamsPanel.getVideoSteps() + " steps · CFG " + cfgText
                + " · " + samplingParamsPanel.getVideoDuration() + " s");
        refreshPreflight();
    }

    private JPanel buildReviewDrawer(Font subLabelFont) {
        JPanel drawer = new JPanel();
        drawer.setLayout(new BoxLayout(drawer, BoxLayout.Y_AXIS));
        drawer.setOpaque(false);
        drawer.setAlignmentX(Component.LEFT_ALIGNMENT);
        drawer.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));

        JLabel referenceLabel = new JLabel("Reference clip");
        referenceLabel.setFont(subLabelFont);
        referenceLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        drawer.add(referenceLabel);
        drawer.add(Box.createVerticalStrut(4));

        JPanel referenceRow = new JPanel(new BorderLayout(6, 0));
        referenceRow.setOpaque(false);
        referenceRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        referenceRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        referenceClipField = new JTextField();
        referenceClipField.setFont(new Font("SansSerif", Font.PLAIN, 12));
        referenceClipField.setToolTipText("Optional local clip. Its duration guides pacing. The subject stays the idea above.");
        referenceRow.add(referenceClipField, BorderLayout.CENTER);
        referenceBrowse = new JButton("Browse...");
        referenceBrowse.setFont(new Font("SansSerif", Font.PLAIN, 11));
        referenceBrowse.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("Select reference clip");
            chooser.setFileFilter(new FileNameExtensionFilter("Video", "mp4", "mov", "mkv", "webm"));
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                referenceClipField.setText(chooser.getSelectedFile().getAbsolutePath());
                refreshPlanPreview();
            }
        });
        referenceRow.add(referenceBrowse, BorderLayout.EAST);
        drawer.add(referenceRow);
        drawer.add(Box.createVerticalStrut(6));

        conceptPreview = new JTextArea(4, 20);
        conceptPreview.setEditable(false);
        conceptPreview.setLineWrap(true);
        conceptPreview.setWrapStyleWord(true);
        conceptPreview.setFont(new Font("SansSerif", Font.PLAIN, 12));
        conceptPreview.setToolTipText("Scene roles and lengths before generation starts.");
        JScrollPane previewScroll = new JScrollPane(conceptPreview);
        previewScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        previewScroll.setPreferredSize(new Dimension(100, 88));
        previewScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));
        drawer.add(previewScroll);
        return drawer;
    }

    private void refreshPreflight() {
        if (preflightLabel == null || productionCombo == null || samplingParamsPanel == null) {
            return;
        }
        try {
            ProductionChoices choices = currentChoices();
            int scenes = choices.preset().suggestSceneCount(choices.idea());
            ModelRoutingAdvisor.RoutingDecision routing = ModelRoutingAdvisor.route(
                    choices.preset(), choices.requestedModel(), choices.vramGib(),
                    !getSpeakerImagePath().isBlank());
            ReferencePacingGuide.PacingPlan pacing = ReferencePacingGuide.guide(choices.preset(), scenes, null);
            boolean ffmpegMissing = !ffmpegLooksPresent();
            ProductionPreflight.PreflightPlan plan = ProductionPreflight.plan(
                    choices.preset(), scenes, pacing.totalSeconds(), choices.width(), choices.height(),
                    routing, !ffmpegMissing, ffmpegMissing, !ffmpegMissing, true, true, pacing.note());
            preflightLabel.setText("<html><body style='width:280px'>" + escapeHtml(plan.oneLine()) + "</body></html>");
            preflightLabel.setToolTipText(String.join("\n", plan.lines()));
        } catch (RuntimeException ex) {
            preflightLabel.setText("Preflight will be shown when the run starts.");
        }
    }

    private void refreshPlanPreview() {
        if (conceptPreview == null || productionCombo == null) {
            return;
        }
        ProductionChoices choices = currentChoices();
        int scenes = choices.preset().suggestSceneCount(choices.idea());
        ReferencePacingGuide.PacingPlan pacing = ReferencePacingGuide.guide(choices.preset(), scenes, null);
        StringBuilder text = new StringBuilder(pacing.note());
        if (choices.referenceClip() != null && !choices.referenceClip().isBlank()) {
            text.append("\nReference: ").append(choices.referenceClip())
                    .append("\nDuration is read when the run starts.");
        }
        for (String line : ConceptOutline.outline(choices.idea(), choices.preset(), pacing)) {
            text.append('\n').append(line);
        }
        conceptPreview.setText(text.toString());
        conceptPreview.setCaretPosition(0);
    }

    private boolean ffmpegLooksPresent() {
        if (configService == null) {
            return ProductionEnvironment.looksPresent("ffmpeg");
        }
        try {
            return ProductionEnvironment.looksPresent(configService.getFfmpegPath());
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private static String escapeHtml(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * @return the production preset, resume flag, and reference clip currently shown
     */
    public ProductionChoices currentChoices() {
        ProductionPipelinePreset preset = ProductionPipelinePreset.CINEMATIC;
        if (productionCombo != null && productionCombo.getSelectedItem() instanceof ProductionPipelinePreset selected) {
            preset = selected;
        }
        Double vram = presetCoordinator == null ? null : presetCoordinator.detectedVramGib();
        return new ProductionChoices(
                getPromptSubject(),
                preset,
                resumeRunBox == null || resumeRunBox.isSelected(),
                referenceClipField == null ? "" : referenceClipField.getText(),
                getSelectedModel(),
                samplingParamsPanel == null ? 0 : getVideoWidth(),
                samplingParamsPanel == null ? 0 : getVideoHeight(),
                vram);
    }

    public boolean isFineTuneOpen() {
        return fineTuneBox != null && fineTuneBox.isSelected();
    }

    /**
     * Sets the action callback when the Suggest / Deconstruct Subject button is clicked.
     *
     * @param action the callback to execute
     */
    public void setOnSuggestSubject(Runnable action) {
        if (btnSuggestSubject != null && action != null) {
            btnSuggestSubject.addActionListener(e -> action.run());
        }
    }

    /**
     * Sets the action callback when the Auto-Pilot button is clicked.
     *
     * @param action the callback to execute
     */
    public void setOnAutoPilot(Runnable action) {
        if (btnAutoPilot != null && action != null) {
            btnAutoPilot.addActionListener(e -> action.run());
        }
    }

    /**
     * Disables or enables interactive action buttons during execution.
     *
     * @param disabled true to disable buttons, false to enable
     */
    public void setButtonsDisabled(boolean disabled) {
        VideoArchitectThemeHandler.setButtonsDisabled(disabled, btnSuggestSubject, btnAutoPilot,
                btnReapplyHwPreset, btnRefreshModels, referenceBrowse);
        SwingUtilities.invokeLater(() -> {
            if (productionCombo != null) {
                productionCombo.setEnabled(!disabled);
            }
            if (resumeRunBox != null) {
                resumeRunBox.setEnabled(!disabled);
            }
        });
    }

    /**
     * Returns the hardware profile badge label.
     *
     * @return the badge label
     */
    public JLabel getHardwareProfileBadge() {
        return hardwareProfileBadge;
    }

    /**
     * Returns the video model combo box.
     *
     * @return the combo box
     */
    public JComboBox<String> getVideoModelCombo() {
        return videoModelCombo;
    }

    /**
     * Returns the video preset description label.
     *
     * @return the preset label
     */
    public JLabel getVideoPresetLabel() {
        return videoPresetLabel;
    }

    /**
     * Returns the prompt subject input text field.
     *
     * @return the subject text field
     */
    public JTextComponent getPromptSubjectField() {
        return promptSubjectField;
    }

    /**
     * Returns the deconstruct / suggest subject button.
     *
     * @return the suggest button
     */
    public JButton getBtnSuggestSubject() { return btnSuggestSubject; }
    public JTextField getSpeakerImageField() { return speakerImageField; }
    public JSpinner getVideoWidthSpinner() { return samplingParamsPanel.getVideoWidthSpinner(); }
    public JSpinner getVideoHeightSpinner() { return samplingParamsPanel.getVideoHeightSpinner(); }
    public JSpinner getVideoDurationSpinner() { return samplingParamsPanel.getVideoDurationSpinner(); }
    public JSpinner getVideoStepsSpinner() { return samplingParamsPanel.getVideoStepsSpinner(); }
    public JSpinner getVideoCfgSpinner() { return samplingParamsPanel.getVideoCfgSpinner(); }
    public JSpinner getVideoMotionSpinner() { return samplingParamsPanel.getVideoMotionSpinner(); }
    public JButton getBtnAutoPilot() { return btnAutoPilot; }
    public String getPromptSubject() { return promptSubjectField != null ? promptSubjectField.getText().trim() : ""; }
    public String getActorAnchor() { return actorAnchorField != null ? actorAnchorField.getText().trim() : ""; }
    public JTextField getActorAnchorField() { return actorAnchorField; }
    public String getSelectedModel() { return videoModelCombo != null ? (String) videoModelCombo.getSelectedItem() : ""; }
    public String getSpeakerImagePath() { return speakerImageField != null ? speakerImageField.getText().trim() : ""; }
    public int getVideoWidth() { return samplingParamsPanel.getVideoWidth(); }
    public int getVideoHeight() { return samplingParamsPanel.getVideoHeight(); }
    public int getVideoDuration() { return samplingParamsPanel.getVideoDuration(); }
    public int getVideoSteps() { return samplingParamsPanel.getVideoSteps(); }
    public double getVideoCfg() { return samplingParamsPanel.getVideoCfg(); }
    public int getVideoMotion() { return samplingParamsPanel.getVideoMotion(); }

    /** @return the selected local script LLM identifier (e.g. 'gemma-3-4b') */
    public String getSelectedLocalLlm() {
        return samplingParamsPanel != null ? samplingParamsPanel.getSelectedLocalLlm() : "gemma-3-4b";
    }

    /**
     * Sets the selected local script LLM identifier.
     *
     * @param model model identifier
     */
    public void setSelectedLocalLlm(String model) {
        if (samplingParamsPanel != null) {
            samplingParamsPanel.setSelectedLocalLlm(model);
        }
    }

    /**
     * Refreshes model items from the dynamic strategy registry while preserving active selection if possible.
     */
    public void refreshModelStrategies() {
        if (strategyRegistry != null && strategyRegistry.getDisplayNames().length > 0 && videoModelCombo != null) {
            String selected = getSelectedModel();
            videoModelCombo.removeAllItems();
            for (String name : strategyRegistry.getDisplayNames()) {
                videoModelCombo.addItem(name);
            }
            if (selected != null && !selected.isBlank()) {
                videoModelCombo.setSelectedItem(selected);
            }
        }
    }
}
