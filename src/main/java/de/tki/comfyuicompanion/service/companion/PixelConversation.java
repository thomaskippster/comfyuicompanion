package de.tki.comfyuicompanion.service.companion;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Turns a local English transcript into a short spoken reply. Audio never leaves the machine.
 */
public final class PixelConversation {

    public String reply(String heard, List<RankedHint> hints, CompanionLanguageModel model, boolean allowModel) {
        String text = heard == null ? "" : heard.trim();
        if (text.isEmpty()) {
            return "I didn't catch that. Come a little closer to the microphone and try again.";
        }
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.contains("hello") || lower.contains("hi ") || lower.equals("hi") || lower.contains("hey")) {
            return "Hey. I'm Pixel. Hover over me, or ask me what needs attention.";
        }
        if (lower.contains("how are you") || lower.contains("how're you")) {
            return "Warm and plugged in. The screen's on, and I'm watching the corner of the window.";
        }
        if (lower.contains("who are you") || lower.contains("your name")) {
            return "I'm Pixel, the monitor on the desk. I keep an eye on the setup and answer in English.";
        }
        if (lower.contains("thank")) {
            return "Anytime. I'll stay right here.";
        }
        if (allowModel && model != null && model.backend() != CompanionLlmBackend.RULES) {
            try {
                Optional<String> spoken = model.complete(CompanionPromptSanitizer.VOICE_PROMPT, "The user said: " + text);
                String cleaned = CompanionPromptSanitizer.cleanReply(spoken.orElse(""));
                if (!cleaned.isEmpty()) {
                    return cleaned;
                }
            } catch (RuntimeException ignored) {
                // The local line below is the fallback.
            }
        }
        if (hints != null && !hints.isEmpty() && asksForHelp(lower)) {
            return english(hints.get(0));
        }
        return "I'm with you. Ask about the setup, or just say hello.";
    }

    private static boolean asksForHelp(String lower) {
        return lower.contains("help") || lower.contains("setup") || lower.contains("comfy")
                || lower.contains("wrong") || lower.contains("suggest") || lower.contains("what should");
    }

    static String english(RankedHint hint) {
        return switch (hint.hint().id()) {
            case "comfy-missing" -> "ComfyUI is not installed yet. Open Settings and point me at it.";
            case "comfy-unreachable" -> "ComfyUI was started, but it is not answering. The console usually shows why.";
            case "bridge-missing" -> "The companion bridge is not in the custom nodes folder yet.";
            case "bridge-outdated" -> "The bridge is old, so the local connection is rejected. I can lay the current one over it.";
            case "settings-unconfigured" -> "The ComfyUI folder or the models folder is still empty.";
            case "github-missing" -> "Git is not available, so I cannot fetch ComfyUI or custom nodes.";
            case "video-models-missing" -> "Video Architect is on, and some of its weights are still missing.";
            case "video-nodes-missing" -> "Video Architect still needs Video Helper Suite or frame interpolation.";
            case "huggingface-missing" -> "A gated video weight is missing, and there is no Hugging Face token in the vault yet.";
            default -> "One thing worth a look: " + hint.hint().title() + ".";
        };
    }
}
