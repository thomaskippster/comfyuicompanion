package de.tki.comfyuicompanion.service.companion;

/**
 * Which local model, if any, may write a suggestion. Cloud models are never selected.
 */
public enum CompanionLlmBackend {
    QWEN,
    GEMMA,
    RULES
}
