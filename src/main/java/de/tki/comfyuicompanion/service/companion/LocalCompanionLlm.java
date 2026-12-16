package de.tki.comfyuicompanion.service.companion;

import de.tki.comfyuicompanion.service.impl.LocalGemmaService;

import java.util.Optional;

/**
 * Talks to the GGUF model already managed by {@link LocalGemmaService}. Qwen wins when it is
 * the configured preset and the file is on disk; otherwise Gemma; otherwise the caller uses rules.
 */
public final class LocalCompanionLlm implements CompanionLanguageModel {

    private final LocalGemmaService gemmaService;
    private final CompanionLlmSelection.Choice choice;

    public LocalCompanionLlm(LocalGemmaService gemmaService) {
        this.gemmaService = gemmaService;
        this.choice = CompanionLlmSelection.choose(
                gemmaService == null || gemmaService.getActivePreset() == null
                        ? null : gemmaService.getActivePreset().getId(),
                this::downloaded);
    }

    @Override
    public CompanionLlmBackend backend() {
        return choice.backend();
    }

    @Override
    public Optional<String> complete(String systemPrompt, String userPrompt) {
        if (gemmaService == null || choice.backend() == CompanionLlmBackend.RULES || choice.presetId() == null) {
            return Optional.empty();
        }
        LocalGemmaService.LlmModelPreset preset = LocalGemmaService.LlmModelPreset.fromId(choice.presetId());
        try {
            String reply = gemmaService.generateCompletion(systemPrompt, userPrompt, 0.4f, 120, preset);
            return Optional.ofNullable(reply);
        } catch (Exception ex) {
            return Optional.empty();
        } finally {
            try {
                gemmaService.unloadModelSync();
            } catch (Exception ignored) {
                // The next ComfyUI run needs the VRAM back even if unload fails loudly elsewhere.
            }
        }
    }

    private boolean downloaded(String presetId) {
        if (gemmaService == null || presetId == null) {
            return false;
        }
        return gemmaService.isModelDownloaded(LocalGemmaService.LlmModelPreset.fromId(presetId));
    }
}
