package de.tki.comfyuicompanion.service.companion;

import java.util.Optional;

/**
 * Local suggestion. Implementations must not call a cloud model.
 */
public interface CompanionLanguageModel {
    CompanionLlmBackend backend();

    /**
     * @return model text, or empty when the model is unavailable
     */
    Optional<String> complete(String systemPrompt, String userPrompt);
}
