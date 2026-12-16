package de.tki.comfyuicompanion.service.companion;

/**
 * Raw inputs for a probe. Token fields are booleans so the probe never receives the secret.
 */
public record CompanionFacts(
        String comfyPath,
        String modelsPath,
        String archivePath,
        String comfyUrl,
        boolean comfyUrlExplicit,
        boolean videoArchitectEnabled,
        boolean huggingFaceTokenPresent,
        boolean civitaiKeyPresent,
        String ttsProvider,
        boolean elevenLabsKeyPresent,
        boolean gitAvailable
) {
}
