package de.tki.comfyuicompanion.service.companion;

import java.util.List;

/**
 * Setup facts the advisor is allowed to see. Paths and secrets never appear here.
 */
public record CompanionSnapshot(
        boolean comfyInstalled,
        boolean settingsConfigured,
        boolean comfyUrlExplicit,
        boolean comfyUrlLoopback,
        String comfyEndpoint,
        boolean comfyReachable,
        CompanionBridgeState bridgeState,
        boolean videoArchitectEnabled,
        List<String> missingVideoModels,
        List<String> missingCustomNodes,
        boolean gitAvailable,
        boolean huggingFaceTokenPresent,
        List<String> missingApiKeyProviders
) {
    public CompanionSnapshot {
        missingVideoModels = missingVideoModels == null ? List.of() : List.copyOf(missingVideoModels);
        missingCustomNodes = missingCustomNodes == null ? List.of() : List.copyOf(missingCustomNodes);
        missingApiKeyProviders = missingApiKeyProviders == null ? List.of() : List.copyOf(missingApiKeyProviders);
        comfyEndpoint = comfyEndpoint == null ? "" : comfyEndpoint;
    }

    public static CompanionSnapshot ready() {
        return new CompanionSnapshot(
                true, true, true, true, "127.0.0.1:8188", true,
                CompanionBridgeState.CURRENT, false, List.of(), List.of(),
                true, true, List.of());
    }
}
