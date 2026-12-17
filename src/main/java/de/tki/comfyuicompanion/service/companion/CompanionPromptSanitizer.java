package de.tki.comfyuicompanion.service.companion;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Builds the only text a local model is allowed to read. Paths, tokens and bearer values stay out.
 */
public final class CompanionPromptSanitizer {

    static final String SYSTEM_PROMPT = """
            Du bist Pixel, der Retro-Monitor in Companion for ComfyUI.
            Antworte auf Deutsch in höchstens zwei kurzen Sätzen.
            Schlage eine konkrete Verbesserung für Workflow, Prompt oder Einstellungen vor.
            Nenne keine Schlüssel, Tokens, Passwörter oder Dateipfade.
            Keine Aufzählungen und kein Markdown.
            """;

    static final String VOICE_PROMPT = """
            You are Pixel, a retro CRT monitor robot in Companion for ComfyUI.
            Reply in natural spoken English, in one or two short sentences.
            You are talking out loud, so do not use lists or markdown.
            Never mention keys, tokens, passwords, or file paths.
            """;

    private static final Pattern SECRET = Pattern.compile(
            "(?i)(\\bhf_[A-Za-z0-9]{8,}|\\bsk-[A-Za-z0-9]{8,}|\\bghp_[A-Za-z0-9]{8,}|github_pat_|bearer\\s+\\S+|\\bapi[_ -]?key\\s*[:=]|\\btoken\\s*[:=])");
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9._+-]{1,80}");

    private CompanionPromptSanitizer() {
    }

    public static String statePrompt(CompanionSnapshot snapshot) {
        if (snapshot == null) {
            return "Zustand: unbekannt";
        }
        StringBuilder text = new StringBuilder();
        text.append("Zustand:\n");
        text.append("comfyInstalliert=").append(yes(snapshot.comfyInstalled())).append('\n');
        text.append("comfyErreichbar=").append(yes(snapshot.comfyReachable() && snapshot.comfyUrlLoopback())).append('\n');
        text.append("bridge=").append(snapshot.bridgeState().name()).append('\n');
        text.append("videoArchitect=").append(yes(snapshot.videoArchitectEnabled())).append('\n');
        text.append("fehlendeModelle=").append(names(snapshot.missingVideoModels())).append('\n');
        text.append("fehlendeNodes=").append(names(snapshot.missingCustomNodes())).append('\n');
        text.append("git=").append(yes(snapshot.gitAvailable())).append('\n');
        text.append("huggingFaceToken=").append(snapshot.huggingFaceTokenPresent() ? "vorhanden" : "fehlt").append('\n');
        text.append("fehlendeApiKeys=").append(names(snapshot.missingApiKeyProviders())).append('\n');
        String prompt = text.toString();
        if (containsSecret(prompt)) {
            return "Zustand: unvollständig, sensible Angaben wurden entfernt.";
        }
        return prompt;
    }

    public static boolean containsSecret(String text) {
        return text != null && SECRET.matcher(text).find();
    }

    public static String cleanReply(String reply) {
        if (reply == null) {
            return "";
        }
        String trimmed = reply.replace('\r', ' ').replace('\n', ' ').trim();
        if (trimmed.length() > 280) {
            trimmed = trimmed.substring(0, 280).trim();
        }
        if (containsSecret(trimmed) || trimmed.contains(":\\") || trimmed.contains("://")) {
            return "";
        }
        return trimmed;
    }

    private static String names(List<String> values) {
        List<String> safe = new ArrayList<>();
        for (String value : values) {
            if (value == null) {
                continue;
            }
            String cleaned = value.trim();
            if (!SAFE_NAME.matcher(cleaned).matches() || containsSecret(cleaned)) {
                continue;
            }
            safe.add(cleaned);
        }
        return safe.isEmpty() ? "keine" : String.join(", ", safe).toLowerCase(Locale.ROOT);
    }

    private static String yes(boolean value) {
        return value ? "ja" : "nein";
    }
}
