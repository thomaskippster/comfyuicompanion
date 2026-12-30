package de.tki.comfyuicompanion.service;

import org.json.JSONObject;

/**
 * Interface for configuration and settings management.
 * Decouples interface contract from implementation for testability.
 */
public interface IConfigService {
    
    // ========================================
    // VAULT & ENCRYPTION
    // ========================================
    
    void unlock(String password) throws Exception;
    boolean isUnlocked();
    boolean hasVault();
    void resetVault();
    boolean isVaultFresh();
    
    // ========================================
    // API KEYS & TOKENS
    // ========================================
    

    String getHfToken();
    void setHfToken(String token);
    
    String getCivitaiApiKey();
    void setCivitaiApiKey(String key);
    
    String getApiToken();
    
    String getElevenLabsApiKey();
    void setElevenLabsApiKey(String apiKey);
    
    String getElevenLabsVoiceId();
    void setElevenLabsVoiceId(String voiceId);
    
    // ========================================
    // PATHS & DIRECTORIES
    // ========================================
    
    String getComfyUIPath();
    void setComfyUIPath(String path);
    
    String getExtraComfyUIPath();
    void setExtraComfyUIPath(String path);
    
    String getModelsPath();
    void setModelsPath(String path);
    
    String getArchivePath();
    void setArchivePath(String path);
    
    String getComfyUIUrl();
    void setComfyUIUrl(String url);
    
    String getPythonPath();
    void setPythonPath(String path);
    
    String getComfyWorkingDir();
    void setComfyWorkingDir(String dir);
    
    String getResolvedInputDetailDir();
    String getResolvedOutputDir();
    
    java.io.File getUserWorkflowsDir();
    java.io.File getShippedWorkflowsDir();
    String getAppDataPath();
    java.io.File getFileInAppData(String filename);
    
    // ========================================
    // LAUNCH & PROCESS
    // ========================================
    
    String getComfyLaunchCommand();
    void setComfyLaunchCommand(String cmd);
    
    String getActiveProfile();
    void setActiveProfile(String profileId);
    
    // ========================================
    // DOWNLOAD SETTINGS
    // ========================================
    
    int getMaxParallelDownloads();
    void setMaxParallelDownloads(int threads);
    
    int getDownloadSpeedLimit();
    void setDownloadSpeedLimit(int kbps);
    
    int getSegmentsPerFile();
    void setSegmentsPerFile(int segments);
    
    // ========================================
    // FEATURE TOGGLES
    // ========================================
    
    boolean isFastHashEnabled();
    void setFastHashEnabled(boolean enabled);
    
    boolean isBackgroundModeEnabled();
    void setBackgroundModeEnabled(boolean enabled);
    
    boolean isShutdownAfterDownloadEnabled();
    void setShutdownAfterDownloadEnabled(boolean enabled);
    
    boolean isRestartAfterDownloadEnabled();
    void setRestartAfterDownloadEnabled(boolean enabled);
    
    boolean isDarkMode();
    void setDarkMode(boolean enabled);
    
    boolean isPromptLabEnabled();
    void setPromptLabEnabled(boolean enabled);
    
    boolean isVideoArchitectEnabled();
    void setVideoArchitectEnabled(boolean enabled);

    boolean is16GbVramOptimizationEnabled();
    void set16GbVramOptimizationEnabled(boolean enabled);

    boolean isLastFrameChainingEnabled();
    void setLastFrameChainingEnabled(boolean enabled);

    boolean isTwoPhaseRenderingEnabled();
    void setTwoPhaseRenderingEnabled(boolean enabled);

    String getLocalLlmModel();
    void setLocalLlmModel(String model);

    boolean isAudioLipSyncEnabled();
    void setAudioLipSyncEnabled(boolean enabled);

    String getLipSyncEngine();
    void setLipSyncEngine(String engine);
    
    boolean isBlueprintGalleryEnabled();
    void setBlueprintGalleryEnabled(boolean enabled);
    
    /**
     * Checks if the Civitai Model Hub gallery tab is enabled. Defaults to false.
     *
     * @return true if enabled, false otherwise
     * @deprecated Civitai Model Hub is now permanently integrated into the Blueprint Gallery tab as a sub-tab.
     */
    @Deprecated
    boolean isCivitaiGalleryEnabled();

    /**
     * Configures whether the Civitai Model Hub gallery tab is enabled.
     *
     * @param enabled true to enable, false to disable
     * @deprecated Civitai Model Hub is now permanently integrated into the Blueprint Gallery tab as a sub-tab.
     */
    @Deprecated
    void setCivitaiGalleryEnabled(boolean enabled);
    
    boolean isHideComfyUI();
    void setHideComfyUI(boolean enabled);
    
    boolean isUseSymlinksOnRestore();
    void setUseSymlinksOnRestore(boolean enabled);
    
    // ========================================
    // AI & LLM SETTINGS
    // ========================================
    

    String getQwenTtsModelRepo();
    void setQwenTtsModelRepo(String repo);
    
    String getQwenTtsModelPath();
    void setQwenTtsModelPath(String path);
    
    boolean isQwenTtsModelAuto();
    void setQwenTtsModelAuto(boolean auto);
    
    String getQwenTtsVoice();
    void setQwenTtsVoice(String voice);
    
    String getTtsProvider();
    void setTtsProvider(String provider);
    
    String getPiperPath();
    void setPiperPath(String path);
    
    String getPiperModelPath();
    void setPiperModelPath(String path);
    
    String getSpeakerImagePath();
    void setSpeakerImagePath(String path);
    
    String getXttsUrl();
    void setXttsUrl(String url);
    
    String getFfmpegPath();
    
    // ========================================
    // PERSISTENCE & STORAGE
    // ========================================
    
    void save();
    void savePromptLabSession(JSONObject data);
    JSONObject getPromptLabSession();
    
    void savePendingDownloads(String json);
    String loadPendingDownloads();
    
    // ========================================
    // AUTO-DISCOVERY & INITIALIZATION
    // ========================================
    
    void autoDiscoverPaths();

    /**
     * @param force when true, scan again even if a discovery just finished
     */
    default void autoDiscoverPaths(boolean force) {
        autoDiscoverPaths();
    }
    void loadExtraModelPaths();
    void ensureExtraComfyUIDirectories();
    void updateExtraModelPathsYaml();
}
