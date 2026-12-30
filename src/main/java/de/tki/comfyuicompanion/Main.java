package de.tki.comfyuicompanion;

import com.formdev.flatlaf.FlatLaf;
import de.tki.comfyuicompanion.config.AppConfig;
import de.tki.comfyuicompanion.controller.DownloadManagerController;
import de.tki.comfyuicompanion.controller.MissingCustomNodesInstallCoordinator;
import de.tki.comfyuicompanion.controller.PromptLabController;
import de.tki.comfyuicompanion.controller.PromptLabModelResolver;
import de.tki.comfyuicompanion.domain.LaunchProfile;
import de.tki.comfyuicompanion.domain.ModelInfo;
import de.tki.comfyuicompanion.exception.GlobalUncaughtExceptionHandler;
import de.tki.comfyuicompanion.service.*;
import de.tki.comfyuicompanion.service.impl.*;
import de.tki.comfyuicompanion.ui.*;
import de.tki.comfyuicompanion.ui.civitai.CivitaiGalleryTab;
import de.tki.comfyuicompanion.ui.dialog.MainDialogCoordinator;
import de.tki.comfyuicompanion.util.BackgroundExecutor;
import de.tki.comfyuicompanion.util.PlatformUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Main application window and coordinator for Companion for ComfyUI.
 */
@Component
public class Main extends JFrame {
    private static final Logger logger = LoggerFactory.getLogger(Main.class);
    private static volatile ConfigurableApplicationContext appContext;

    private final IModelAnalyzer analyzer;
    private final IDownloadManager downloadManager;
    private final IWorkflowService workflowService;
    private final IModelSearchService searchService;
    private final IModelValidator modelValidator;
    private final RestBridgeService restBridge;
    private final ArchiveService archiveService;
    private final IComfyLifecycleService lifecycleService;
    private final ComfyDiagnosticService diagnosticService;
    private final ProfileManager profileManager;
    private final EnvironmentBootstrapperImpl bootstrapper;
    private final ComfyProcessController processController;
    private final CivitaiService civitaiService;
    private final HuggingFaceService huggingFaceService;

    private ConfigService configService;
    private IComfyTemplateService comfyTemplateService;
    private LocalAIService localAIService;
    private ModelListService modelListService;
    private ModelHashRegistry hashRegistry;
    private LocalModelScanner localScanner;
    private PathResolver pathResolver;
    private VersionService versionService;
    private IModelArchitectureService modelArchitectureService;
    private HardwareMonitorService hardwareMonitorService;
    private UpdaterService updaterService;
    private VideoArchitectTab videoArchitectTab; private BlueprintGalleryTab blueprintGalleryTab; private CivitaiGalleryTab civitaiGalleryTab;
    private DependencyService dependencyService;
    private BackgroundExecutor backgroundExecutor;
    private ProcessTracker processTracker;
    private PromptBlueprintApiService promptBlueprintApiService;
    private ComfyApiClient comfyApiClient;
    private PromptLabView promptLabView; private PromptLabController promptLabController;
    private DownloadManagerView downloadManagerView; private DownloadManagerController downloadManagerController;
    private IWorkflowDownloader workflowDownloader;
    private AppLifecycleManager appLifecycleManager;
    private IDefaultCacheBootstrapper defaultCacheBootstrapper;
    private ComfyInstallationScanner comfyInstallationScanner;
    private MissingCustomNodesInstallCoordinator missingNodesInstaller;
    private LocalGemmaService localGemmaService;
    private de.tki.comfyuicompanion.ui.companion.AnimeCompanionController animeCompanion;

    private MainWindowBuilder.MainWindowComponents uiComponents;
    private MainWindowLifecycleHandler lifecycleHandler;
    private ComfyBridgeManager comfyBridgeManager;
    private MainDialogCoordinator dialogCoordinator;
    private ComfyExecutionCoordinator executionCoordinator;

    private Image appIcon;
    private String currentFileName = "input.json";

    // Legacy test/reflection access fields
    JLabel statusLabel;
    JTextArea jsonInputArea;
    JButton downloadButton, pauseButton, stopButton;
    DefaultTableModel tableModel;
    JLabel activeAiModelLabel;
    boolean isDownloading;

    final Set<String> comfyCheckpoints = ConcurrentHashMap.newKeySet();
    final Set<String> comfyUnetModels = ConcurrentHashMap.newKeySet();
    final Set<String> comfyClips = ConcurrentHashMap.newKeySet();
    final Set<String> comfyVaes = ConcurrentHashMap.newKeySet();
    final Set<String> comfyClipTypes = ConcurrentHashMap.newKeySet();
    final Set<String> comfyUnetWeightDtypes = ConcurrentHashMap.newKeySet();

    /**
     * Backward-compatible alias for the external AppConfig.
     */
    public static class AppConfig extends de.tki.comfyuicompanion.config.AppConfig {}

    /**
     * Legacy 14-parameter constructor for tests and minimalist instantiation.
     */
    public Main(IModelAnalyzer analyzer, IDownloadManager downloadManager, IWorkflowService workflowService,
                IModelSearchService searchService, IModelValidator modelValidator, RestBridgeService restBridge,
                ArchiveService archiveService, IComfyLifecycleService lifecycleService, ComfyDiagnosticService diagnosticService,
                ProfileManager profileManager, EnvironmentBootstrapperImpl bootstrapper, ComfyProcessController processController,
                CivitaiService civitaiService, HuggingFaceService huggingFaceService) {
        this(analyzer, downloadManager, workflowService, searchService, modelValidator, restBridge,
             archiveService, lifecycleService, diagnosticService, profileManager, bootstrapper, processController,
             civitaiService, huggingFaceService,
             null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
    }

    @Autowired
    public Main(IModelAnalyzer analyzer, IDownloadManager downloadManager, IWorkflowService workflowService,
                IModelSearchService searchService, IModelValidator modelValidator, RestBridgeService restBridge,
                ArchiveService archiveService, IComfyLifecycleService lifecycleService, ComfyDiagnosticService diagnosticService,
                ProfileManager profileManager, EnvironmentBootstrapperImpl bootstrapper, ComfyProcessController processController,
                CivitaiService civitaiService, HuggingFaceService huggingFaceService,
                @Autowired(required = false) ConfigService configService,
                @Autowired(required = false) IComfyTemplateService comfyTemplateService,
                @Autowired(required = false) LocalAIService localAIService,
                @Autowired(required = false) ModelListService modelListService,
                @Autowired(required = false) ModelHashRegistry hashRegistry,
                @Autowired(required = false) LocalModelScanner localScanner,
                @Autowired(required = false) PathResolver pathResolver,
                @Autowired(required = false) VersionService versionService,
                @Autowired(required = false) IModelArchitectureService modelArchitectureService,
                @Autowired(required = false) HardwareMonitorService hardwareMonitorService,
                @Autowired(required = false) UpdaterService updaterService,
                @Autowired(required = false) VideoArchitectTab videoArchitectTab,
                @Autowired(required = false) BlueprintGalleryTab blueprintGalleryTab,
                @Autowired(required = false) CivitaiGalleryTab civitaiGalleryTab,
                @Autowired(required = false) DependencyService dependencyService,
                @Autowired(required = false) BackgroundExecutor backgroundExecutor,
                @Autowired(required = false) ProcessTracker processTracker,
                @Autowired(required = false) PromptBlueprintApiService promptBlueprintApiService,
                @Autowired(required = false) ComfyApiClient comfyApiClient,
                @Autowired(required = false) PromptLabView promptLabView,
                @Autowired(required = false) PromptLabController promptLabController,
                @Autowired(required = false) DownloadManagerView downloadManagerView,
                @Autowired(required = false) DownloadManagerController downloadManagerController,
                @Autowired(required = false) IWorkflowDownloader workflowDownloader,
                @Autowired(required = false) AppLifecycleManager appLifecycleManager,
                @Autowired(required = false) IDefaultCacheBootstrapper defaultCacheBootstrapper,
                @Autowired(required = false) ComfyInstallationScanner comfyInstallationScanner) {
        
        this.analyzer = analyzer; this.downloadManager = downloadManager; this.workflowService = workflowService;
        this.searchService = searchService; this.modelValidator = modelValidator; this.restBridge = restBridge;
        this.archiveService = archiveService; this.lifecycleService = lifecycleService; this.diagnosticService = diagnosticService;
        this.profileManager = profileManager; this.bootstrapper = bootstrapper; this.processController = processController;
        this.civitaiService = civitaiService; this.huggingFaceService = huggingFaceService; this.configService = configService;
        this.comfyTemplateService = comfyTemplateService; this.localAIService = localAIService; this.modelListService = modelListService;
        this.hashRegistry = hashRegistry; this.localScanner = localScanner; this.pathResolver = pathResolver;
        this.versionService = versionService; this.modelArchitectureService = modelArchitectureService;
        this.hardwareMonitorService = hardwareMonitorService; this.updaterService = updaterService;
        this.videoArchitectTab = videoArchitectTab; this.blueprintGalleryTab = blueprintGalleryTab;
        this.civitaiGalleryTab = civitaiGalleryTab; this.dependencyService = dependencyService;
        this.backgroundExecutor = backgroundExecutor; this.processTracker = processTracker;
        this.promptBlueprintApiService = promptBlueprintApiService; this.comfyApiClient = comfyApiClient;
        this.promptLabView = promptLabView; this.promptLabController = promptLabController;
        this.downloadManagerView = downloadManagerView; this.downloadManagerController = downloadManagerController;
        this.workflowDownloader = workflowDownloader;
        this.appLifecycleManager = appLifecycleManager != null ? appLifecycleManager :
                new AppLifecycleManager(configService, modelListService, processController, downloadManager, hardwareMonitorService, processTracker, defaultCacheBootstrapper);
        this.defaultCacheBootstrapper = defaultCacheBootstrapper;
        this.comfyInstallationScanner = comfyInstallationScanner != null ? comfyInstallationScanner : 
            new ComfyInstallationScanner(configService, bootstrapper, profileManager);

        if (this.lifecycleService != null) {
            this.lifecycleService.setOnBrowserLaunched(() -> SwingUtilities.invokeLater(() -> {
                refreshPromptLabModels();
                if (blueprintGalleryTab != null) {
                    blueprintGalleryTab.refreshAllData();
                }
            }));
        }
    }

    private ComfyExecutionCoordinator getExecutionCoordinator() {
        if (executionCoordinator == null) {
            executionCoordinator = new ComfyExecutionCoordinator(this, processController, profileManager,
                    configService, backgroundExecutor, updaterService, bootstrapper, promptLabController,
                    () -> this.uiComponents);
        }
        return executionCoordinator;
    }

    public void launch(String[] args) {
        GlobalUncaughtExceptionHandler.register();

        Path appData = Paths.get(System.getProperty("user.home"), ".comfyui-companion");
        try {
            Files.createDirectories(appData);
        } catch (Exception ex) {
            logger.error("FATAL: Cannot create application data directory: {} - {}", appData, ex.getMessage());
            JOptionPane.showMessageDialog(null, "Cannot create application data directory:\n" + appData + "\n\n" + ex.getMessage(), "Startup Error", JOptionPane.ERROR_MESSAGE);
        }
        profileManager.init(appData);

        if (PlatformUtils.isMac()) {
            System.setProperty("apple.laf.useScreenMenuBar", "true");
            System.setProperty("apple.awt.application.name", "Companion for ComfyUI");
            System.setProperty("apple.awt.application.appearance", "system");
        }

        restBridge.setWorkflowConsumer(workflowJson -> SwingUtilities.invokeLater(() -> {
            logger.info("[Main] WorkflowConsumer triggered - bringing to front.");
            loadWorkflowExternal("remote_workflow", workflowJson);
            setVisible(true);
            setExtendedState(JFrame.NORMAL);
            toFront();
            requestFocus();
        }));

        restBridge.startServer();

        lifecycleHandler = new MainWindowLifecycleHandler(this, configService, downloadManager, lifecycleService, 
            processController, appLifecycleManager, appContext, null);
        lifecycleHandler.registerShutdownHooks();

        boolean unlocked = appLifecycleManager.unlockDefaultVault();
        if (!unlocked) System.exit(0);

        // Arm bridge auth only after the vault is unlocked so the generated/stored api_token is available.
        if (configService != null) {
            restBridge.setApiToken(configService.getApiToken());
        }

        setupTheme(configService != null && configService.isDarkMode());

        SwingUtilities.invokeLater(() -> {
            try {
                initUI();
                setupTheme(configService != null && configService.isDarkMode());

                if (lifecycleHandler != null) {
                    lifecycleHandler.setupTrayIcon(appIcon);
                    lifecycleHandler.setupWindowListener();
                }
                
                if (uiComponents.settingsPanelCoordinator != null) {
                    uiComponents.settingsPanelCoordinator.loadSettingsIntoUI();
                }
                if (animeCompanion != null && configService != null) {
                    animeCompanion.setEnabled(configService.isAnimeCompanionEnabled());
                }
                updateAiModelDisplay();

                if (uiComponents.dashboardPanelCoordinator != null) {
                    uiComponents.dashboardPanelCoordinator.refreshVersions(versionService, configService);
                }

                if (hardwareMonitorService != null) {
                    hardwareMonitorService.start(stats -> SwingUtilities.invokeLater(() -> {
                        if (uiComponents.dashboardPanelCoordinator != null) {
                            uiComponents.dashboardPanelCoordinator.updateHardwareUI(stats);
                        }
                        if (animeCompanion != null && stats != null) {
                            animeCompanion.noteHardware(stats.vramTotal, stats.ramTotal, stats.hasNvidia);
                            animeCompanion.noteRendering(processController != null && processController.isRunning());
                        }
                    }));
                }

                setVisible(true);
                if (blueprintGalleryTab != null) blueprintGalleryTab.refreshAllData();
                scanAndVerifyComfyUIInstallation(false);
            } catch (Exception e) {
                logger.error("Critical UI Error", e);
                JOptionPane.showMessageDialog(null, "Critical UI Error: " + e.getMessage());
            }
        });
    }

    private void initUI() {
        loadIcon();
        uiComponents = new MainWindowBuilder.MainWindowComponents();
        MainWindowBuilder builder = new MainWindowBuilder(this, configService, profileManager, lifecycleService,
                updaterService, hashRegistry, modelValidator, civitaiService, downloadManager,
                modelArchitectureService, processController, backgroundExecutor, localAIService,
                comfyApiClient, blueprintGalleryTab, civitaiGalleryTab, videoArchitectTab, promptLabView,
                promptLabController, downloadManagerView, downloadManagerController);
        
        builder.buildUI(uiComponents, 
            p -> startComfyUI(p, false, configService != null && !configService.isHideComfyUI()),
            this::performFullServiceRestart,
            this::showInstallationDialog,
            this::showPathsDialog,
            () -> scanAndVerifyComfyUIInstallation(true),
            this::triggerEnvironmentRepair,
            this::triggerWslDependencyFix,
            this::showDownloadSettingsDialog,
            this::showVideoArchitectAutoconfigDialog,
            this::showApiKeysDialog,
            this::showHelpDialog,
            this::resetSettings);

        this.statusLabel = uiComponents.statusLabel;
        this.jsonInputArea = uiComponents.jsonInputArea;
        this.downloadButton = uiComponents.downloadButton;
        this.pauseButton = uiComponents.pauseButton;
        this.stopButton = uiComponents.stopButton;
        this.tableModel = uiComponents.tableModel;
        this.activeAiModelLabel = uiComponents.activeAiModelLabel;
        if (uiComponents.promptLabExecutionHandler != null) {
            uiComponents.promptLabExecutionHandler.setMissingNodesInstaller(missingNodesInstaller);
        }
        attachAnimeCompanion();
    }

    @Autowired(required = false)
    public void setLocalGemmaService(LocalGemmaService localGemmaService) {
        this.localGemmaService = localGemmaService;
    }

    private void attachAnimeCompanion() {
        if (animeCompanion != null) {
            return;
        }
        animeCompanion = new de.tki.comfyuicompanion.ui.companion.AnimeCompanionController(
                configService,
                localGemmaService,
                new de.tki.comfyuicompanion.service.companion.CompanionEnvironmentProbe(),
                new de.tki.comfyuicompanion.service.companion.CompanionActionRouter.Targets() {
                    @Override
                    public void openSettings() { selectMainTab("Settings"); }
                    @Override
                    public void openPaths() { showPathsDialog(); }
                    @Override
                    public void scanComfy() { scanAndVerifyComfyUIInstallation(true); }
                    @Override
                    public void installBridge() { showInstallationDialog(); }
                    @Override
                    public void openApiKeys() { showApiKeysDialog(); }
                    @Override
                    public void openVideoSetup() { showVideoArchitectAutoconfigDialog(); }
                    @Override
                    public void openDownloads() { selectMainTab("Download Manager"); }
                    @Override
                    public void openModelSearch(String name) {
                        selectMainTab("Download Manager");
                        if (downloadManagerView != null) {
                            downloadManagerView.showRequestedModel(name);
                        }
                    }
                    @Override
                    public void openImageLab() { selectMainTab("Image Lab"); }
                    @Override
                    public void openVideoTab() { selectMainTab("Video Architect (Beta)"); }
                    @Override
                    public void openWorkflowHub() { selectMainTab("Workflow Hub"); }
                    @Override
                    public void openDashboard() { selectMainTab("Dashboard"); }
                    @Override
                    public void openGallery() { selectMainTab("Output Gallery"); }
                    @Override
                    public void openUpdates() {
                        selectMainTab("Dashboard");
                        new de.tki.comfyuicompanion.ui.AutoUpdaterDialog(Main.this, updaterService).setVisible(true);
                    }
                    @Override
                    public void openSnapshots() {
                        selectMainTab("Dashboard");
                        new de.tki.comfyuicompanion.ui.dialog.SnapshotRollbackDialog(Main.this,
                                new de.tki.comfyuicompanion.service.impl.CustomNodeSnapshotService(configService)).setVisible(true);
                    }
                    @Override
                    public void openStorage() {
                        selectMainTab("Dashboard");
                        new de.tki.comfyuicompanion.ui.DeduplicationDialog(Main.this, configService, modelValidator, hashRegistry).setVisible(true);
                    }
                    @Override
                    public void openModelUpdates() {
                        selectMainTab("Dashboard");
                        new de.tki.comfyuicompanion.ui.ModelUpdateCheckerDialog(Main.this, configService, hashRegistry,
                                modelValidator, civitaiService, downloadManager).setVisible(true);
                    }
                    @Override
                    public void startComfy() {
                        selectMainTab("Dashboard");
                        de.tki.comfyuicompanion.domain.LaunchProfile profile = null;
                        if (uiComponents != null && uiComponents.dashboardPanelCoordinator != null
                                && uiComponents.dashboardPanelCoordinator.getLaunchProfilePanel() != null) {
                            profile = uiComponents.dashboardPanelCoordinator.getLaunchProfilePanel().getSelectedProfile();
                        }
                        startComfyUI(profile, false, configService != null && !configService.isHideComfyUI());
                    }
                    @Override
                    public void generateImage(String prompt) {
                        selectMainTab("Image Lab");
                        if (promptLabController != null) {
                            promptLabController.submitSpokenPrompt(prompt);
                        }
                    }
                    @Override
                    public void generateVideo(String idea) {
                        selectMainTab("Video Architect");
                        if (videoArchitectTab != null && videoArchitectTab.getConfigPanel() != null
                                && videoArchitectTab.getConfigPanel().getPromptSubjectField() != null
                                && idea != null && !idea.isBlank()) {
                            videoArchitectTab.getConfigPanel().getPromptSubjectField().setText(idea.trim());
                        }
                    }
                });
        animeCompanion.setConsoleSink(line -> {
            if (uiComponents != null && uiComponents.dashboardPanelCoordinator != null
                    && uiComponents.dashboardPanelCoordinator.getDashboardConsolePanel() != null) {
                de.tki.comfyuicompanion.ui.panel.DashboardConsolePanel console =
                        uiComponents.dashboardPanelCoordinator.getDashboardConsolePanel();
                console.setExpanded(true);
                console.appendLog(line);
            }
        });
        animeCompanion.setVisibilityListener(enabled -> {
            if (uiComponents != null && uiComponents.settingsPanelCoordinator != null
                    && uiComponents.settingsPanelCoordinator.getCompanionCheck() != null
                    && uiComponents.settingsPanelCoordinator.getCompanionCheck().isSelected() != enabled) {
                uiComponents.settingsPanelCoordinator.getCompanionCheck().setSelected(enabled);
            }
        });
        if (uiComponents.settingsPanelCoordinator != null) {
            uiComponents.settingsPanelCoordinator.setOnCompanionToggled(animeCompanion::setEnabled);
        }
        animeCompanion.watchComfyLaunches(() -> processController != null && processController.shouldReportUnreachable());
        animeCompanion.install(this);
        if (uiComponents.mainTabs != null) {
            uiComponents.mainTabs.addChangeListener(e -> animeCompanion.keepPlace());
        }
    }

    private void selectMainTab(String title) {
        if (uiComponents == null || uiComponents.mainTabs == null || title == null) {
            return;
        }
        String wanted = title.toLowerCase(java.util.Locale.ROOT);
        for (int i = 0; i < uiComponents.mainTabs.getTabCount(); i++) {
            String tab = uiComponents.mainTabs.getTitleAt(i);
            if (tab != null && tab.toLowerCase(java.util.Locale.ROOT).contains(wanted)) {
                uiComponents.mainTabs.setSelectedIndex(i);
                return;
            }
        }
    }

    /**
     * Injects the custom node installation coordinator used by the Image Lab for unresolved nodes.
     *
     * @param missingNodesInstaller coordinator bean; optional
     */
    @Autowired(required = false)
    public void setMissingNodesInstaller(MissingCustomNodesInstallCoordinator missingNodesInstaller) {
        this.missingNodesInstaller = missingNodesInstaller;
    }

    public void setupTheme(boolean darkMode) {
        if (uiComponents != null) {
            MainWindowBuilder.setupTheme(darkMode, uiComponents, this, videoArchitectTab, blueprintGalleryTab, civitaiGalleryTab, downloadManagerView, promptLabView);
        } else {
            try {
                ThemeManager.applyTheme(darkMode);
                FlatLaf.updateUI();
                SwingUtilities.updateComponentTreeUI(this);
            } catch (Exception e) {
                logger.error("Theme setup failed: {}", e.getMessage());
            }
        }
        if (animeCompanion != null) {
            animeCompanion.refreshTheme();
        }
    }

    private void loadIcon() {
        try (InputStream is = getClass().getResourceAsStream("/icons/app_icon.jpg")) {
            if (is != null) {
                appIcon = ImageIO.read(is);
                setIconImage(appIcon);
            }
        } catch (IOException e) {
            logger.error("Could not load app icon: {}", e.getMessage());
        }
    }

    public void updateTabVisibility() {
        MainWindowTabManager.updateTabVisibility(uiComponents, configService);
    }

    public void updateAiModelDisplay() {
        if (backgroundExecutor == null) return;
        backgroundExecutor.execute(() -> {
            final boolean hasGemma = localAIService != null && localAIService.isLocalGemmaDownloaded();
            SwingUtilities.invokeLater(() -> {
                if (promptLabView != null && promptLabView.getBtnSuggestSubject() != null) {
                    promptLabView.getBtnSuggestSubject().setToolTipText(hasGemma
                            ? "Suggest creative expansions for this subject using local Gemma."
                            : "Download local Gemma model to unlock suggestions.");
                }
                String activeText = hasGemma ? "Active AI: Local Gemma" : "Active AI: None / Cloud";
                if (uiComponents != null && uiComponents.activeAiModelLabel != null) {
                    uiComponents.activeAiModelLabel.setText(activeText);
                }
                if (downloadManagerView != null && downloadManagerView.getActiveAiModelLabel() != null) {
                    downloadManagerView.getActiveAiModelLabel().setText(activeText);
                }
            });
        });
    }

    public void startComfyUI(LaunchProfile selected, boolean clearConsole, boolean openBrowser) {
        getExecutionCoordinator().startComfyUI(selected, clearConsole, openBrowser);
    }

    public void performFullServiceRestart() { getExecutionCoordinator().performFullServiceRestart(); }
    public void triggerEnvironmentRepair() { getExecutionCoordinator().triggerEnvironmentRepair(); }
    public void triggerWslDependencyFix() { getExecutionCoordinator().triggerWslDependencyFix(); }

    public boolean scanAndVerifyComfyUIInstallation(boolean showDialogIfFound) {
        return comfyInstallationScanner.scanAndVerifyInstallation(this, showDialogIfFound, () -> {
            syncBridgeFiles();
            if (uiComponents != null && uiComponents.dashboardPanelCoordinator != null) {
                uiComponents.dashboardPanelCoordinator.refreshVersions(versionService, configService);
            }
        }, () -> {
            if (uiComponents != null && uiComponents.dashboardPanelCoordinator != null) {
                uiComponents.dashboardPanelCoordinator.refreshVersions(versionService, configService);
            }
            if (blueprintGalleryTab != null) blueprintGalleryTab.refreshAllData(true);
            refreshPromptLabModels();
        }, () -> {
            if (uiComponents != null && uiComponents.mainTabs != null && uiComponents.blueprintGalleryWrapper != null) {
                uiComponents.mainTabs.setSelectedComponent(uiComponents.blueprintGalleryWrapper);
            }
        });
    }

    public void syncBridgeFiles() {
        if (comfyBridgeManager == null) comfyBridgeManager = new ComfyBridgeManager(configService, pathResolver);
        comfyBridgeManager.syncBridgeFiles();
    }

    private MainDialogCoordinator getDialogCoordinator() {
        if (dialogCoordinator == null) {
            dialogCoordinator = new MainDialogCoordinator(this, configService, lifecycleService, dependencyService, backgroundExecutor != null ? backgroundExecutor.getExecutor() : null);
        }
        return dialogCoordinator;
    }

    private void showInstallationDialog() {
        getDialogCoordinator().showInstallationDialog(this::syncBridgeFiles, dlg -> {
            if (comfyBridgeManager == null) comfyBridgeManager = new ComfyBridgeManager(configService, pathResolver);
            comfyBridgeManager.installComfyUIBridge(configService != null ? configService.getComfyUIPath() : "", dlg);
        });
    }

    private void showPathsDialog() {
        getDialogCoordinator().showPathsDialog(() -> {
            if (uiComponents != null && uiComponents.dashboardPanelCoordinator != null) uiComponents.dashboardPanelCoordinator.refreshVersions(versionService, configService);
            if (blueprintGalleryTab != null) blueprintGalleryTab.refreshAllData(true);
            refreshPromptLabModels();
        }, this::syncBridgeFiles);
    }

    private void showDownloadSettingsDialog() { getDialogCoordinator().showDownloadSettingsDialog(); }
    private void showVideoArchitectAutoconfigDialog() { getDialogCoordinator().showVideoArchitectAutoconfigDialog(); }
    private void showApiKeysDialog() { getDialogCoordinator().showApiKeysDialog(this::updateAiModelDisplay); }
    private void showHelpDialog() { getDialogCoordinator().showHelpDialog(); }

    private void resetSettings() {
        getDialogCoordinator().resetSettings(() -> {
            if (uiComponents != null && uiComponents.settingsPanelCoordinator != null) {
                uiComponents.settingsPanelCoordinator.loadSettingsIntoUI();
            }
            updateTabVisibility();
            setupTheme(configService != null && configService.isDarkMode());
        });
    }

    public void importWorkflow(File file) {
        if (downloadManagerController != null && uiComponents != null) {
            downloadManagerController.importWorkflow(file, uiComponents.mainTabs, uiComponents.downloadManagerPanel);
        }
    }

    public void focusDownloadTabAndSelectModels(List<ModelInfo> missingModels) {
        if (uiComponents != null && uiComponents.mainTabs != null) uiComponents.mainTabs.setSelectedIndex(1);
        if (downloadManagerController != null) downloadManagerController.focusDownloadTabAndSelectModels(missingModels);
    }

    public String getWorkspaceWorkflowJson() {
        return (uiComponents != null && uiComponents.jsonInputArea != null) ? uiComponents.jsonInputArea.getText() : "";
    }

    public void loadWorkflowExternal(String name, String json) {
        SwingUtilities.invokeLater(() -> {
            if (uiComponents != null && uiComponents.jsonInputArea != null) {
                uiComponents.jsonInputArea.setText(json);
                currentFileName = name != null ? name + ".json" : "library_workflow.json";
                if (downloadManagerController != null) {
                    downloadManagerController.analyzeJsonContent();
                    downloadManagerController.searchMissingOnline(false);
                    downloadManagerController.onCheckMissingCustomNodes();
                }
                if (uiComponents.mainTabs != null) uiComponents.mainTabs.setSelectedIndex(1);
            }
        });
    }

    public void refreshPromptLabModels() {
        if (promptLabController != null) promptLabController.refreshPromptLabModels();
    }

    private PromptLabModelResolver createModelResolver() {
        PromptLabModelResolver r = new PromptLabModelResolver(modelArchitectureService);
        r.getComfyClips().addAll(this.comfyClips); r.getComfyVaes().addAll(this.comfyVaes); r.getComfyClipTypes().addAll(this.comfyClipTypes);
        r.getComfyCheckpoints().addAll(this.comfyCheckpoints); r.getComfyUnetModels().addAll(this.comfyUnetModels); r.getComfyUnetWeightDtypes().addAll(this.comfyUnetWeightDtypes);
        return r;
    }
    private String resolveClipForModel(String selectedModel) { return createModelResolver().resolveClipForModel(selectedModel); }
    private String resolveClipType(String clipModel, String selectedModel) { return createModelResolver().resolveClipType(clipModel, selectedModel); }
    private String resolveVaeForModel(String modelName) { return createModelResolver().resolveVaeForModel(modelName); }
    private void analyzeJsonContent() { if (downloadManagerController != null) downloadManagerController.analyzeJsonContent(); }

    public static void main(String[] args) {
        GlobalUncaughtExceptionHandler.register();
        FlatLaf.setUseNativeWindowDecorations(true);
        ThemeManager.applyTheme(true);
        appContext = new AnnotationConfigApplicationContext(AppConfig.class);
        appContext.getBean(Main.class).launch(args);
    }
}
