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
            You are Pixel, the retro monitor in Companion for ComfyUI.
            Answer in English, at most two short sentences.
            If the user names a screen, say you will open that tab. Do not tell them to download models or name weight files.
            Never mention keys, tokens, passwords, or file paths.
            No lists and no markdown.
            """;

    static final String VOICE_PROMPT = """
            You are Pixel, a retro CRT monitor in Companion for ComfyUI. You know this app:
            Dashboard launches and stops ComfyUI. Image Lab makes stills. Video Architect makes clips.
            Workflow Hub loads graphs. Gallery shows outputs. Settings holds folders. Downloads fetches models.
            The user prompt names the answer language. SPEAK in that language, one or two sentences, no lists or markdown.
            Then append these lines exactly:
            ACTION: NONE
            DETAIL:
            ACTION is one of NONE, OPEN_IMAGE_LAB, OPEN_VIDEO_TAB, OPEN_GALLERY, OPEN_WORKFLOW_HUB, OPEN_SETTINGS, OPEN_DASHBOARD, OPEN_DOWNLOADS, START_COMFY, GENERATE_IMAGE, GENERATE_VIDEO.
            DETAIL is the picture, video or model name in the user's words, otherwise empty.
            Do not invent downloads or quote weight file names. Never mention keys, tokens, passwords, or file paths.
            """;

    private static final Pattern SECRET = Pattern.compile(
            "(?i)(\\bhf_[A-Za-z0-9]{8,}|\\bsk-[A-Za-z0-9]{8,}|\\bghp_[A-Za-z0-9]{8,}|github_pat_|bearer\\s+\\S+|\\bapi[_ -]?key\\s*[:=]|\\btoken\\s*[:=])");
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9._+-]{1,80}");

    private CompanionPromptSanitizer() {
    }

    public static String voiceState(CompanionSnapshot snapshot) {
        if (snapshot == null) {
            return "Setup state: unknown";
        }
        return "Setup: comfyInstalled=" + yes(snapshot.comfyInstalled())
                + " comfyReachable=" + yes(snapshot.comfyReachable() && snapshot.comfyUrlLoopback())
                + " bridge=" + snapshot.bridgeState().name()
                + " videoArchitect=" + yes(snapshot.videoArchitectEnabled())
                + " git=" + yes(snapshot.gitAvailable());
    }

    public static String statePrompt(CompanionSnapshot snapshot) {
        if (snapshot == null) {
            return "State: unknown";
        }
        StringBuilder text = new StringBuilder();
        text.append("State:\n");
        text.append("comfyInstalled=").append(yes(snapshot.comfyInstalled())).append('\n');
        text.append("comfyReachable=").append(yes(snapshot.comfyReachable() && snapshot.comfyUrlLoopback())).append('\n');
        text.append("bridge=").append(snapshot.bridgeState().name()).append('\n');
        text.append("videoArchitect=").append(yes(snapshot.videoArchitectEnabled())).append('\n');
        text.append("git=").append(yes(snapshot.gitAvailable())).append('\n');
        text.append("huggingFaceToken=").append(snapshot.huggingFaceTokenPresent() ? "present" : "missing").append('\n');
        String prompt = text.toString();
        if (containsSecret(prompt)) {
            return "State: incomplete, sensitive values were removed.";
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
