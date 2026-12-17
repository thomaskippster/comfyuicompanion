package de.tki.comfyuicompanion.service.companion;

/**
 * One German speech-bubble card. {@code id} is stable so dismiss and snooze can hide it.
 */
public record CompanionHint(
        String id,
        CompanionMood mood,
        String title,
        String message,
        String actionLabel,
        CompanionAction action,
        boolean suggestion
) {
}
