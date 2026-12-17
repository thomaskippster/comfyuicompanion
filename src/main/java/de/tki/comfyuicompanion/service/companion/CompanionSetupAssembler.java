package de.tki.comfyuicompanion.service.companion;

import de.tki.comfyuicompanion.service.impl.ConfigService;

import java.io.File;

/**
 * Adds measured hardware and settings flags onto the path scan. Unknown values stay null.
 */
public final class CompanionSetupAssembler {

    private CompanionSetupAssembler() {
    }

    public static SetupSnapshot assemble(CompanionSnapshot raw, ConfigService config,
                                         Integer vramGb, Integer ramGb, Boolean cpuOnly, boolean rendering,
                                         boolean comfyLaunchAttempted) {
        SetupSnapshot base = SetupSnapshot.from(raw);
        SetupSnapshot.Builder builder = SetupSnapshot.builder()
                .comfyInstalled(base.comfyInstalled)
                .settingsConfigured(base.settingsConfigured)
                .comfyUrlExplicit(base.comfyUrlExplicit)
                .comfyUrlLoopback(base.comfyUrlLoopback)
                .comfyEndpoint(base.comfyEndpoint)
                .comfyReachable(base.comfyReachable)
                .comfyLaunchAttempted(comfyLaunchAttempted)
                .bridgeState(base.bridgeState)
                .videoArchitectEnabled(base.videoArchitectEnabled)
                .missingVideoModels(base.missingVideoModels)
                .missingCustomNodes(base.missingCustomNodes)
                .gitAvailable(base.gitAvailable)
                .huggingFaceTokenPresent(base.huggingFaceTokenPresent)
                .missingApiKeyProviders(base.missingApiKeyProviders)
                .vramGb(vramGb)
                .ramGb(ramGb)
                .cpuOnly(cpuOnly)
                .comfyRendering(rendering);
        if (config != null) {
            builder.imageLabEnabled(config.isPromptLabEnabled())
                    .workflowHubEnabled(config.isBlueprintGalleryEnabled())
                    .vaultPresent(config.hasVault())
                    .bridgeTokenPresent(config.getApiToken() != null && !config.getApiToken().isBlank())
                    .firstRun(config.isVaultFresh());
            String models = config.getModelsPath();
            if (models != null && !models.isBlank()) {
                builder.freeDiskMb(new File(models).getUsableSpace() / (1024L * 1024L));
            }
        }
        return builder.build();
    }
}
