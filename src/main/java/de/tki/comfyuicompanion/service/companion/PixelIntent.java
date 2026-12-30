package de.tki.comfyuicompanion.service.companion;

import java.util.Locale;

/**
 * Maps a spoken or typed request onto a screen in Companion for ComfyUI.
 * A clear request navigates immediately, so a language-model sentence cannot drop the tab change.
 */
public final class PixelIntent {

    /**
     * A destination and the English line Pixel says while opening it.
     *
     * @param action screen to open, or {@link CompanionAction#NONE} for small talk
     * @param spoken short English reply
     */
    public record Hit(CompanionAction action, String spoken) {
    }

    private record Rule(CompanionAction action, String spoken, String[] needles) {
        boolean matches(String lower) {
            for (String needle : needles) {
                if (containsToken(lower, needle)) {
                    return true;
                }
            }
            return false;
        }
    }

    private static final Rule[] RULES = {
            rule(CompanionAction.OPEN_VIDEO_SETUP,
                    "Video setup is the checklist for Video Architect. I'll open that.",
                    "video setup"),
            rule(CompanionAction.OPEN_VIDEO_TAB,
                    "Video Architect is for clips. I'll open that tab — Master Story or a start image, then render.",
                    "video architect", "image to video", "img2vid", "video tab", "make a video",
                    "animate", "animation", "film", "movie", "clip", "video"),
            rule(CompanionAction.OPEN_IMAGE_LAB,
                    "Image Lab is where stills are made. I'll open that tab — prompt in, then Generate.",
                    "image lab", "prompt lab", "imagelab", "txt2img", "text to image",
                    "generate an image", "make an image", "draw", "picture", "photo", "still", "image",
                    "bild", "foto", "erzeuge ein bild"),
            rule(CompanionAction.OPEN_WORKFLOW_HUB,
                    "Workflow Hub holds the graphs. I'll open that tab so you can load a template.",
                    "workflow hub", "workflow", "blueprint", "node graph", "graph", "template", "custom node"),
            rule(CompanionAction.OPEN_GALLERY,
                    "The gallery shows recent outputs. I'll open that tab.",
                    "output gallery", "gallery", "my outputs", "recent output", "result",
                    "galerie", "ausgabe"),
            rule(CompanionAction.OPEN_DOWNLOADS,
                    "Downloads is where checkpoints and LoRAs come in. I'll open that tab.",
                    "download manager", "open downloads", "download a", "fetch a model", "get a checkpoint"),
            rule(CompanionAction.OPEN_API_KEYS,
                    "API keys live in the vault. I'll open that screen and I won't read the secrets out loud.",
                    "api key", "hugging face", "civitai"),
            rule(CompanionAction.OPEN_PATHS,
                    "Paths is where the ComfyUI and model folders are set. I'll open that.",
                    "model folder", "comfy folder", "paths", "folder path"),
            rule(CompanionAction.OPEN_SETTINGS,
                    "Settings is folders and options. I'll open that tab.",
                    "settings", "preferences", "options", "einstellungen"),
            rule(CompanionAction.INSTALL_BRIDGE,
                    "The bridge connects Companion to ComfyUI. I'll start that install.",
                    "bridge"),
            rule(CompanionAction.OPEN_DASHBOARD,
                    "The dashboard is where you launch ComfyUI. I'll switch to that tab.",
                    "launch comfy", "start comfy", "restart comfy", "dashboard", "console",
                    "starte comfy", "konsole"),
            rule(CompanionAction.OPEN_SNAPSHOTS,
                    "Snapshots keep a restore point. I'll open that.",
                    "snapshots", "snapshot", "rollback"),
            rule(CompanionAction.OPEN_STORAGE,
                    "Storage Optimizer cleans duplicate models. I'll open that.",
                    "storage", "disk space", "optimizer", "duplicates", "duplicate"),
            rule(CompanionAction.OPEN_MODEL_UPDATES,
                    "Model updates checks whether a weight you already have has a newer build. I'll open that.",
                    "model update", "upgrade model"),
            rule(CompanionAction.OPEN_UPDATES,
                    "Updates is where Companion and ComfyUI get checked. I'll open that.",
                    "updates", "update", "upgrade"),
            rule(CompanionAction.SCAN_COMFY,
                    "I'll scan for the ComfyUI install.",
                    "scan comfy", "find comfy"),
            rule(CompanionAction.NONE,
                    "Hey. I'm Pixel. Name a tab and I'll open it: image, video, workflow, gallery, or setup.",
                    "hello", "hi", "hey", "hiya"),
            rule(CompanionAction.NONE,
                    "Warm and plugged in. Tell me which tab you want and I'll switch to it.",
                    "how are you", "how're you"),
            rule(CompanionAction.NONE,
                    "I'm Pixel, the monitor on the desk. I can open any tab in this companion.",
                    "who are you", "your name"),
            rule(CompanionAction.NONE,
                    "Anytime. I'll stay right here.",
                    "thank", "thanks")
    };

    private PixelIntent() {
    }

    /**
     * Finds the first screen that matches the utterance.
     *
     * @param heard what the user said or typed
     * @return the hit, or null when nothing in the app map matches
     */
    public static Hit match(String heard) {
        if (heard == null || heard.isBlank()) {
            return null;
        }
        String lower = heard.toLowerCase(Locale.ROOT);
        for (Rule rule : RULES) {
            if (rule.matches(lower)) {
                return new Hit(rule.action, rule.spoken);
            }
        }
        return null;
    }

    private static Rule rule(CompanionAction action, String spoken, String... needles) {
        return new Rule(action, spoken, needles);
    }

    private static boolean containsToken(String lower, String needle) {
        int from = 0;
        while (from <= lower.length() - needle.length()) {
            int at = lower.indexOf(needle, from);
            if (at < 0) {
                return false;
            }
            boolean start = at == 0 || !Character.isLetterOrDigit(lower.charAt(at - 1));
            int end = at + needle.length();
            boolean finish = end >= lower.length() || !Character.isLetterOrDigit(lower.charAt(end));
            if (start && finish) {
                return true;
            }
            from = at + 1;
        }
        return false;
    }
}
