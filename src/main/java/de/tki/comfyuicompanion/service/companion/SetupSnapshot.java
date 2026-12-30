package de.tki.comfyuicompanion.service.companion;

import de.tki.comfyuicompanion.service.pipeline.quality.VideoHardwareTier;

import java.util.ArrayList;
import java.util.List;

/**
 * Facts Pixel may rank on. Null means "not measured", and rules must not treat that as a problem.
 * Paths and secret values are never stored here.
 */
public final class SetupSnapshot {

    public final boolean comfyInstalled;
    public final boolean settingsConfigured;
    public final boolean comfyUrlExplicit;
    public final boolean comfyUrlLoopback;
    public final String comfyEndpoint;
    public final boolean comfyReachable;
    /** True after a start button launched ComfyUI and that launch is no longer in progress. */
    public final boolean comfyLaunchAttempted;
    public final CompanionBridgeState bridgeState;
    public final boolean videoArchitectEnabled;
    public final List<String> missingVideoModels;
    public final List<String> missingCustomNodes;
    public final boolean gitAvailable;
    public final boolean huggingFaceTokenPresent;
    public final List<String> missingApiKeyProviders;

    public final Boolean imageLabEnabled;
    public final Boolean workflowHubEnabled;
    public final Boolean firstRun;
    public final Boolean cpuOnly;
    public final Integer vramGb;
    public final Integer ramGb;
    public final Long freeDiskMb;
    public final VideoHardwareTier selectedVideoTier;
    public final Boolean tiledVaeEnabled;
    public final Boolean clipOffloadEnabled;
    public final Boolean fp8Weights;
    public final Boolean bf16Weights;
    public final Boolean hasVae;
    public final Boolean hasTextEncoder;
    public final Boolean hasUpscaler;
    public final Boolean hasSdxl;
    public final Boolean hasFlux;
    public final Boolean extraPathsConfigured;
    public final Integer duplicateModelCount;
    public final Integer unusedLargeModelCount;
    public final Boolean nodesOutdated;
    public final Boolean nodeConflict;
    public final Boolean nodeSnapshotPresent;
    public final Integer missingWorkflowNodeCount;
    public final Boolean recentPromptWeak;
    public final Boolean negativePromptEmpty;
    public final Boolean cfgTooHighForVideo;
    public final Boolean stepsTooHighForFastWan;
    public final Boolean upscaleStageEnabled;
    public final Boolean refineStageEnabled;
    public final Boolean interpolateStageEnabled;
    public final Boolean savedWorkflowsEmpty;
    public final Boolean vaultPresent;
    public final Boolean bridgeTokenPresent;
    public final Boolean autoUpdateEnabled;
    public final Boolean comfyUpdateAvailable;
    public final Boolean appUpdateAvailable;
    public final Boolean logsLarge;
    public final Long outputFolderMb;
    public final Long tempFolderMb;
    public final Boolean recentOom;
    public final Boolean comfyRendering;
    public final Integer batchSize;

    private SetupSnapshot(Builder b) {
        this.comfyInstalled = b.comfyInstalled;
        this.settingsConfigured = b.settingsConfigured;
        this.comfyUrlExplicit = b.comfyUrlExplicit;
        this.comfyUrlLoopback = b.comfyUrlLoopback;
        this.comfyEndpoint = b.comfyEndpoint == null ? "" : b.comfyEndpoint;
        this.comfyReachable = b.comfyReachable;
        this.comfyLaunchAttempted = b.comfyLaunchAttempted;
        this.bridgeState = b.bridgeState == null ? CompanionBridgeState.NOT_APPLICABLE : b.bridgeState;
        this.videoArchitectEnabled = b.videoArchitectEnabled;
        this.missingVideoModels = List.copyOf(b.missingVideoModels);
        this.missingCustomNodes = List.copyOf(b.missingCustomNodes);
        this.gitAvailable = b.gitAvailable;
        this.huggingFaceTokenPresent = b.huggingFaceTokenPresent;
        this.missingApiKeyProviders = List.copyOf(b.missingApiKeyProviders);
        this.imageLabEnabled = b.imageLabEnabled;
        this.workflowHubEnabled = b.workflowHubEnabled;
        this.firstRun = b.firstRun;
        this.cpuOnly = b.cpuOnly;
        this.vramGb = b.vramGb;
        this.ramGb = b.ramGb;
        this.freeDiskMb = b.freeDiskMb;
        this.selectedVideoTier = b.selectedVideoTier;
        this.tiledVaeEnabled = b.tiledVaeEnabled;
        this.clipOffloadEnabled = b.clipOffloadEnabled;
        this.fp8Weights = b.fp8Weights;
        this.bf16Weights = b.bf16Weights;
        this.hasVae = b.hasVae;
        this.hasTextEncoder = b.hasTextEncoder;
        this.hasUpscaler = b.hasUpscaler;
        this.hasSdxl = b.hasSdxl;
        this.hasFlux = b.hasFlux;
        this.extraPathsConfigured = b.extraPathsConfigured;
        this.duplicateModelCount = b.duplicateModelCount;
        this.unusedLargeModelCount = b.unusedLargeModelCount;
        this.nodesOutdated = b.nodesOutdated;
        this.nodeConflict = b.nodeConflict;
        this.nodeSnapshotPresent = b.nodeSnapshotPresent;
        this.missingWorkflowNodeCount = b.missingWorkflowNodeCount;
        this.recentPromptWeak = b.recentPromptWeak;
        this.negativePromptEmpty = b.negativePromptEmpty;
        this.cfgTooHighForVideo = b.cfgTooHighForVideo;
        this.stepsTooHighForFastWan = b.stepsTooHighForFastWan;
        this.upscaleStageEnabled = b.upscaleStageEnabled;
        this.refineStageEnabled = b.refineStageEnabled;
        this.interpolateStageEnabled = b.interpolateStageEnabled;
        this.savedWorkflowsEmpty = b.savedWorkflowsEmpty;
        this.vaultPresent = b.vaultPresent;
        this.bridgeTokenPresent = b.bridgeTokenPresent;
        this.autoUpdateEnabled = b.autoUpdateEnabled;
        this.comfyUpdateAvailable = b.comfyUpdateAvailable;
        this.appUpdateAvailable = b.appUpdateAvailable;
        this.logsLarge = b.logsLarge;
        this.outputFolderMb = b.outputFolderMb;
        this.tempFolderMb = b.tempFolderMb;
        this.recentOom = b.recentOom;
        this.comfyRendering = b.comfyRendering;
        this.batchSize = b.batchSize;
    }

    public static SetupSnapshot from(CompanionSnapshot snapshot) {
        if (snapshot == null) {
            return builder().build();
        }
        return builder()
                .comfyInstalled(snapshot.comfyInstalled())
                .settingsConfigured(snapshot.settingsConfigured())
                .comfyUrlExplicit(snapshot.comfyUrlExplicit())
                .comfyUrlLoopback(snapshot.comfyUrlLoopback())
                .comfyEndpoint(snapshot.comfyEndpoint())
                .comfyReachable(snapshot.comfyReachable())
                .bridgeState(snapshot.bridgeState())
                .videoArchitectEnabled(snapshot.videoArchitectEnabled())
                .missingVideoModels(snapshot.missingVideoModels())
                .missingCustomNodes(snapshot.missingCustomNodes())
                .gitAvailable(snapshot.gitAvailable())
                .huggingFaceTokenPresent(snapshot.huggingFaceTokenPresent())
                .missingApiKeyProviders(snapshot.missingApiKeyProviders())
                .build();
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private boolean comfyInstalled;
        private boolean settingsConfigured;
        private boolean comfyUrlExplicit;
        private boolean comfyUrlLoopback;
        private String comfyEndpoint = "";
        private boolean comfyReachable;
        private boolean comfyLaunchAttempted;
        private CompanionBridgeState bridgeState = CompanionBridgeState.NOT_APPLICABLE;
        private boolean videoArchitectEnabled;
        private List<String> missingVideoModels = List.of();
        private List<String> missingCustomNodes = List.of();
        private boolean gitAvailable = true;
        private boolean huggingFaceTokenPresent = true;
        private List<String> missingApiKeyProviders = List.of();
        private Boolean imageLabEnabled;
        private Boolean workflowHubEnabled;
        private Boolean firstRun;
        private Boolean cpuOnly;
        private Integer vramGb;
        private Integer ramGb;
        private Long freeDiskMb;
        private VideoHardwareTier selectedVideoTier;
        private Boolean tiledVaeEnabled;
        private Boolean clipOffloadEnabled;
        private Boolean fp8Weights;
        private Boolean bf16Weights;
        private Boolean hasVae;
        private Boolean hasTextEncoder;
        private Boolean hasUpscaler;
        private Boolean hasSdxl;
        private Boolean hasFlux;
        private Boolean extraPathsConfigured;
        private Integer duplicateModelCount;
        private Integer unusedLargeModelCount;
        private Boolean nodesOutdated;
        private Boolean nodeConflict;
        private Boolean nodeSnapshotPresent;
        private Integer missingWorkflowNodeCount;
        private Boolean recentPromptWeak;
        private Boolean negativePromptEmpty;
        private Boolean cfgTooHighForVideo;
        private Boolean stepsTooHighForFastWan;
        private Boolean upscaleStageEnabled;
        private Boolean refineStageEnabled;
        private Boolean interpolateStageEnabled;
        private Boolean savedWorkflowsEmpty;
        private Boolean vaultPresent;
        private Boolean bridgeTokenPresent;
        private Boolean autoUpdateEnabled;
        private Boolean comfyUpdateAvailable;
        private Boolean appUpdateAvailable;
        private Boolean logsLarge;
        private Long outputFolderMb;
        private Long tempFolderMb;
        private Boolean recentOom;
        private Boolean comfyRendering;
        private Integer batchSize;

        public Builder comfyInstalled(boolean v) { comfyInstalled = v; return this; }
        public Builder settingsConfigured(boolean v) { settingsConfigured = v; return this; }
        public Builder comfyUrlExplicit(boolean v) { comfyUrlExplicit = v; return this; }
        public Builder comfyUrlLoopback(boolean v) { comfyUrlLoopback = v; return this; }
        public Builder comfyEndpoint(String v) { comfyEndpoint = v; return this; }
        public Builder comfyReachable(boolean v) { comfyReachable = v; return this; }
        public Builder comfyLaunchAttempted(boolean v) { comfyLaunchAttempted = v; return this; }
        public Builder bridgeState(CompanionBridgeState v) { bridgeState = v; return this; }
        public Builder videoArchitectEnabled(boolean v) { videoArchitectEnabled = v; return this; }
        public Builder missingVideoModels(List<String> v) { missingVideoModels = v == null ? List.of() : new ArrayList<>(v); return this; }
        public Builder missingCustomNodes(List<String> v) { missingCustomNodes = v == null ? List.of() : new ArrayList<>(v); return this; }
        public Builder gitAvailable(boolean v) { gitAvailable = v; return this; }
        public Builder huggingFaceTokenPresent(boolean v) { huggingFaceTokenPresent = v; return this; }
        public Builder missingApiKeyProviders(List<String> v) { missingApiKeyProviders = v == null ? List.of() : new ArrayList<>(v); return this; }
        public Builder imageLabEnabled(Boolean v) { imageLabEnabled = v; return this; }
        public Builder workflowHubEnabled(Boolean v) { workflowHubEnabled = v; return this; }
        public Builder firstRun(Boolean v) { firstRun = v; return this; }
        public Builder cpuOnly(Boolean v) { cpuOnly = v; return this; }
        public Builder vramGb(Integer v) { vramGb = v; return this; }
        public Builder ramGb(Integer v) { ramGb = v; return this; }
        public Builder freeDiskMb(Long v) { freeDiskMb = v; return this; }
        public Builder selectedVideoTier(VideoHardwareTier v) { selectedVideoTier = v; return this; }
        public Builder tiledVaeEnabled(Boolean v) { tiledVaeEnabled = v; return this; }
        public Builder clipOffloadEnabled(Boolean v) { clipOffloadEnabled = v; return this; }
        public Builder fp8Weights(Boolean v) { fp8Weights = v; return this; }
        public Builder bf16Weights(Boolean v) { bf16Weights = v; return this; }
        public Builder hasVae(Boolean v) { hasVae = v; return this; }
        public Builder hasTextEncoder(Boolean v) { hasTextEncoder = v; return this; }
        public Builder hasUpscaler(Boolean v) { hasUpscaler = v; return this; }
        public Builder hasSdxl(Boolean v) { hasSdxl = v; return this; }
        public Builder hasFlux(Boolean v) { hasFlux = v; return this; }
        public Builder extraPathsConfigured(Boolean v) { extraPathsConfigured = v; return this; }
        public Builder duplicateModelCount(Integer v) { duplicateModelCount = v; return this; }
        public Builder unusedLargeModelCount(Integer v) { unusedLargeModelCount = v; return this; }
        public Builder nodesOutdated(Boolean v) { nodesOutdated = v; return this; }
        public Builder nodeConflict(Boolean v) { nodeConflict = v; return this; }
        public Builder nodeSnapshotPresent(Boolean v) { nodeSnapshotPresent = v; return this; }
        public Builder missingWorkflowNodeCount(Integer v) { missingWorkflowNodeCount = v; return this; }
        public Builder recentPromptWeak(Boolean v) { recentPromptWeak = v; return this; }
        public Builder negativePromptEmpty(Boolean v) { negativePromptEmpty = v; return this; }
        public Builder cfgTooHighForVideo(Boolean v) { cfgTooHighForVideo = v; return this; }
        public Builder stepsTooHighForFastWan(Boolean v) { stepsTooHighForFastWan = v; return this; }
        public Builder upscaleStageEnabled(Boolean v) { upscaleStageEnabled = v; return this; }
        public Builder refineStageEnabled(Boolean v) { refineStageEnabled = v; return this; }
        public Builder interpolateStageEnabled(Boolean v) { interpolateStageEnabled = v; return this; }
        public Builder savedWorkflowsEmpty(Boolean v) { savedWorkflowsEmpty = v; return this; }
        public Builder vaultPresent(Boolean v) { vaultPresent = v; return this; }
        public Builder bridgeTokenPresent(Boolean v) { bridgeTokenPresent = v; return this; }
        public Builder autoUpdateEnabled(Boolean v) { autoUpdateEnabled = v; return this; }
        public Builder comfyUpdateAvailable(Boolean v) { comfyUpdateAvailable = v; return this; }
        public Builder appUpdateAvailable(Boolean v) { appUpdateAvailable = v; return this; }
        public Builder logsLarge(Boolean v) { logsLarge = v; return this; }
        public Builder outputFolderMb(Long v) { outputFolderMb = v; return this; }
        public Builder tempFolderMb(Long v) { tempFolderMb = v; return this; }
        public Builder recentOom(Boolean v) { recentOom = v; return this; }
        public Builder comfyRendering(Boolean v) { comfyRendering = v; return this; }
        public Builder batchSize(Integer v) { batchSize = v; return this; }

        public SetupSnapshot build() {
            return new SetupSnapshot(this);
        }
    }
}
