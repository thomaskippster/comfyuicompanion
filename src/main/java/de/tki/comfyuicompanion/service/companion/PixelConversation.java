package de.tki.comfyuicompanion.service.companion;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Turns a local transcript into a short spoken reply and, when useful, a tab jump.
 * Audio never leaves the machine.
 */
public final class PixelConversation {

    private static final int MEMORY = 6;
    private final Deque<String> memory = new ArrayDeque<>();
    /** Pixel assumes the user speaks English. */

    public String reply(String heard, List<RankedHint> hints, CompanionLanguageModel model, boolean allowModel) {
        return turn(heard, hints, model, allowModel, null).spoken();
    }

    public PixelTurn turn(String heard, List<RankedHint> hints, CompanionLanguageModel model,
                          boolean allowModel, CompanionSnapshot snapshot) {
        String text = heard == null ? "" : heard.trim();
        if (text.isEmpty()) {
            String missed = PixelListenResult.germanUi()
                    ? "Ich habe nichts verstanden. Bitte noch einmal, etwas näher am Mikrofon."
                    : "I didn't catch that. Come a little closer to the microphone and try again.";
            return new PixelTurn(missed, CompanionAction.NONE);
        }
        String lower = text.toLowerCase(Locale.ROOT);
        PixelIntent.Hit hit = PixelIntent.match(text);
        PixelTurn ordered = PixelOrders.interpret(text, hit);
        if (isGeneration(ordered)) {
            remember(text, ordered.spoken());
            return ordered;
        }
        if (allowModel && model != null && model.backend() != CompanionLlmBackend.RULES) {
            try {
                String user = buildUserPrompt(text, snapshot, hints);
                Optional<String> spoken = model.complete(CompanionPromptSanitizer.VOICE_PROMPT, user);
                String raw = spoken.orElse("");
                if (!raw.isBlank()) {
                    PixelTurn parsed = PixelOrders.fromModel(raw, text);
                    if (isGeneration(ordered) && !isGeneration(parsed)) {
                        parsed = ordered;
                    }
                    remember(text, parsed.spoken());
                    return parsed;
                }
            } catch (RuntimeException ignored) {
                // The keyword rules below are the fallback.
            }
        }
        if (ordered != null) {
            remember(text, ordered.spoken());
            return ordered;
        }
        if (hints != null && !hints.isEmpty() && asksForHelp(lower)) {
            RankedHint hint = hints.get(0);
            String help = english(hint);
            remember(text, help);
            CompanionAction action = "Modelle".equals(hint.category())
                    ? CompanionAction.NONE : hint.hint().action();
            return new PixelTurn(help, action);
        }
        String fallback = looksGerman(text)
                ? "Ich bin Pixel. Sag mir Bild, Video, Galerie, Workflow oder Setup, dann öffne ich die richtige Stelle."
                : "I'm Pixel. Ask about images, video, workflows, or the setup, and I'll take you there.";
        remember(text, fallback);
        return new PixelTurn(fallback, CompanionAction.NONE);
    }

    private String buildUserPrompt(String heard, CompanionSnapshot snapshot, List<RankedHint> hints) {
        StringBuilder user = new StringBuilder();
        user.append("Answer language: ").append(looksGerman(heard) ? "German" : "English").append('\n');
        user.append(CompanionPromptSanitizer.voiceState(snapshot)).append('\n');
        if (hints != null && !hints.isEmpty()) {
            user.append("Top hint: ").append(hints.get(0).hint().id()).append('\n');
        }
        if (!memory.isEmpty()) {
            user.append("Recent talk:\n");
            for (String line : memory) {
                user.append(line).append('\n');
            }
        }
        user.append("The user said: ").append(heard);
        return user.toString();
    }

    private void remember(String heard, String spoken) {
        memory.addLast("User: " + clip(heard));
        memory.addLast("Pixel: " + clip(spoken));
        while (memory.size() > MEMORY) {
            memory.removeFirst();
        }
    }

    private static String clip(String text) {
        if (text == null) {
            return "";
        }
        return text.length() > 160 ? text.substring(0, 160) : text;
    }

    private static boolean isGeneration(PixelTurn turn) {
        return turn != null && (turn.action() == CompanionAction.GENERATE_IMAGE
                || turn.action() == CompanionAction.GENERATE_VIDEO);
    }

    static boolean looksEnglish(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        return containsAny(lower, "hello", "please", " the ", "what ", "image", "workflow", "generate", "want ");
    }

    static boolean looksGerman(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        return lower.matches(".*[äöüß].*")
                || containsAny(lower, "hallo", "bitte", "danke", "bild", "erzeug", "einstell", "hilf", "öffne", "starte", "wie geht");
    }

    private static boolean asksForHelp(String lower) {
        return containsAny(lower, "help", "setup", "comfy", "wrong", "suggest", "what should",
                "hilf", "was soll", "einrichten", "warum");
    }

    private static boolean containsAny(String lower, String... needles) {
        for (String needle : needles) {
            if (lower.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    static String english(RankedHint hint) {
        return switch (hint.hint().id()) {
            case "comfy-missing" -> "ComfyUI is not installed yet. I'll open Settings so you can point me at it.";
            case "comfy-unreachable" -> "ComfyUI was started, but it is not answering. The dashboard console usually shows why.";
            case "bridge-missing" -> "The companion bridge is not in the custom nodes folder yet. I can install it.";
            case "bridge-outdated" -> "The bridge is old, so the local connection is rejected. I can lay the current one over it.";
            case "settings-unconfigured" -> "The ComfyUI folder or the models folder is still empty. I'll open Settings.";
            case "github-missing" -> "Git is not available, so I cannot fetch ComfyUI or custom nodes.";
            case "video-models-missing" -> "Video Architect is ready to use with the weights you already have.";
            case "video-nodes-missing" -> "Video Architect still needs Video Helper Suite or frame interpolation.";
            case "huggingface-missing" -> "A gated video weight is missing, and there is no Hugging Face token in the vault yet.";
            default -> "One thing worth a look: " + hint.hint().title() + ".";
        };
    }
}
