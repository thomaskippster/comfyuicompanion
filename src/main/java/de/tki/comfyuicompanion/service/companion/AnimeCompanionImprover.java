package de.tki.comfyuicompanion.service.companion;

import java.util.Optional;

/**
 * Asks the local model for one improvement and falls back to a fixed German tip.
 */
public final class AnimeCompanionImprover {

    public CompanionHint suggest(CompanionSnapshot snapshot, CompanionLanguageModel model) {
        if (model != null && model.backend() != CompanionLlmBackend.RULES) {
            try {
                Optional<String> reply = model.complete(
                        CompanionPromptSanitizer.SYSTEM_PROMPT,
                        CompanionPromptSanitizer.statePrompt(snapshot));
                String cleaned = CompanionPromptSanitizer.cleanReply(reply.orElse(""));
                if (!cleaned.isEmpty()) {
                    return new CompanionHint(
                            "improve-llm",
                            CompanionMood.HAPPY,
                            "Pixel schlägt vor",
                            cleaned,
                            "",
                            CompanionAction.NONE,
                            true);
                }
            } catch (RuntimeException ignored) {
                // Rule text below is the graceful fallback.
            }
        }
        return rule(snapshot);
    }

    public static CompanionHint rule(CompanionSnapshot snapshot) {
        boolean videoReady = snapshot != null && snapshot.videoArchitectEnabled()
                && snapshot.missingVideoModels().isEmpty()
                && snapshot.missingCustomNodes().isEmpty();
        if (videoReady && snapshot.comfyReachable()) {
            return tip("Für 16 GB VRAM lasse ich FastWan bei 832×480 starten, danach RealESRGAN x2 und RIFE. Im Refine reicht Denoise 0,35, damit die Bewegung bleibt.");
        }
        if (snapshot != null && snapshot.comfyReachable()) {
            return tip("Ein Prompt mit Kamera, Licht und einer klaren Bewegung kommt weiter als ein langer Satz. Das Negative darf ruhig kurz bleiben.");
        }
        return new CompanionHint(
                "improve-rules",
                CompanionMood.THINKING,
                "Pixel wartet mit",
                "Sobald die Grundlagen stehen, schaue ich mir Prompt und Einstellungen an. Bis dahin ist ein erreichbares ComfyUI auf 127.0.0.1:8188 der größte Hebel.",
                "",
                CompanionAction.NONE,
                true);
    }

    private static CompanionHint tip(String message) {
        return new CompanionHint(
                "improve-rules",
                CompanionMood.HAPPY,
                "Pixel schlägt vor",
                message,
                "",
                CompanionAction.NONE,
                true);
    }
}
