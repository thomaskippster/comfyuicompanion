package de.tki.comfyuicompanion.service.companion;

import java.util.Locale;

/**
 * Turns a free German or English sentence into a spoken line plus an app action.
 * Keyword hits stay instant. A local model may add ACTION and DETAIL lines.
 */
public final class PixelOrders {

    private PixelOrders() {
    }

    /**
     * Prefers a concrete command hidden in the sentence over a plain tab jump.
     *
     * @param heard what the user said
     * @param hit   the keyword hit, or null
     * @return a turn, or null when the model should decide
     */
    public static PixelTurn interpret(String heard, PixelIntent.Hit hit) {
        if (heard == null || heard.isBlank()) {
            return null;
        }
        boolean german = PixelConversation.looksGerman(heard);
        String requestedModel = requestedModel(heard);
        if (!requestedModel.isBlank()) {
            String spoken = german
                    ? "Ich öffne den Download Manager und suche nach " + requestedModel + "."
                    : "I'll open Downloads and look for " + requestedModel + ".";
            return new PixelTurn(spoken, CompanionAction.OPEN_DOWNLOADS, requestedModel);
        }
        String subject = subject(heard);
        CompanionAction action = hit == null ? CompanionAction.NONE : hit.action();
        if (wantsImage(heard) && !subject.isBlank()) {
            action = CompanionAction.GENERATE_IMAGE;
        } else if (wantsVideo(heard) && !subject.isBlank()) {
            action = CompanionAction.GENERATE_VIDEO;
        } else if (wantsStart(heard)) {
            action = CompanionAction.START_COMFY;
        }
        if (action == CompanionAction.NONE) {
            return hit == null ? null : new PixelTurn(speak(german, action, hit.spoken()), action, "");
        }
        String detail = action == CompanionAction.GENERATE_IMAGE || action == CompanionAction.GENERATE_VIDEO
                ? subject : "";
        String spoken = hit != null && detail.isBlank() && action == hit.action()
                ? speak(german, action, hit.spoken())
                : speak(german, action, "");
        return new PixelTurn(spoken, action, detail);
    }

    /**
     * Reads SPEAK, ACTION and DETAIL lines from a model reply.
     *
     * @param raw   model text
     * @param heard the original request, used when DETAIL is empty
     * @return the turn
     */
    public static PixelTurn fromModel(String raw, String heard) {
        String speak = "";
        CompanionAction action = CompanionAction.NONE;
        String detail = "";
        if (raw != null) {
            for (String line : raw.split("\\R")) {
                String trimmed = line.trim();
                if (starts(trimmed, "SPEAK:")) {
                    speak = trimmed.substring(6).trim();
                } else if (starts(trimmed, "ACTION:")) {
                    action = actionNamed(trimmed.substring(7).trim());
                } else if (starts(trimmed, "DETAIL:")) {
                    detail = trimmed.substring(7).trim();
                }
            }
        }
        if (speak.isBlank()) {
            speak = stripControls(CompanionPromptSanitizer.cleanReply(raw));
        } else {
            speak = stripControls(CompanionPromptSanitizer.cleanReply(speak));
        }
        if (!usable(detail)) {
            detail = "";
        }
        if (detail.isBlank()) {
            detail = subject(heard);
        }
        boolean upgraded = false;
        if ((action == CompanionAction.OPEN_IMAGE_LAB || action == CompanionAction.GENERATE_IMAGE)
                && wantsImage(heard) && usable(detail)) {
            upgraded = action != CompanionAction.GENERATE_IMAGE;
            action = CompanionAction.GENERATE_IMAGE;
        } else if ((action == CompanionAction.OPEN_VIDEO_TAB || action == CompanionAction.GENERATE_VIDEO)
                && wantsVideo(heard) && usable(detail)) {
            upgraded = action != CompanionAction.GENERATE_VIDEO;
            action = CompanionAction.GENERATE_VIDEO;
        }
        if (action == CompanionAction.NONE) {
            PixelTurn local = interpret(heard, PixelIntent.match(heard));
            if (local != null && local.action() != CompanionAction.NONE) {
                return local;
            }
            if (!speak.isBlank()) {
                return new PixelTurn(speak, CompanionAction.NONE, "");
            }
        }
        boolean trustedGeneration = needsDetail(action) && usable(detail);
        if (!trustedGeneration && (action == CompanionAction.NONE || !supports(action, heard) || needsDetail(action))) {
            PixelTurn local = interpret(heard, PixelIntent.match(heard));
            if (local != null && local.action() != CompanionAction.NONE) {
                return local;
            }
            boolean german = PixelConversation.looksGerman(heard);
            String caught = heard == null ? "" : heard.trim();
            if (caught.length() > 80) {
                caught = caught.substring(0, 80).trim();
            }
            String spoken = german
                    ? "Ich habe das nicht als Auftrag verstanden."
                    : "I didn't catch a clear command.";
            if (!caught.isBlank() && usable(caught)) {
                spoken = german
                        ? "Ich habe gehört: " + caught + ". Das war kein klarer Auftrag."
                        : "I heard: " + caught + ". That wasn't a clear command.";
            }
            return new PixelTurn(spoken, CompanionAction.NONE, "");
        }
        boolean german = PixelConversation.looksGerman(heard);
        if (speak.isBlank() || upgraded) {
            speak = speak(german, action, "");
        }
        return new PixelTurn(speak, action, detail);
    }

    static String subject(String heard) {
        if (heard == null) {
            return "";
        }
        String lower = heard.toLowerCase(Locale.ROOT);
        String[] markers = {
                "bild von ", "bild eines ", "bild einer ", "bild vom ",
                "image of ", "picture of ", "photo of ", "foto von ",
                "video of ", "video von ", "clip of ", "film von ", "film of ",
                "generate ", "create ", "make ", "draw ", "paint ", "render ",
                "erzeuge ", "male ", "zeichne "
        };
        for (String marker : markers) {
            int at = lower.indexOf(marker);
            if (at >= 0) {
                String extracted = cleanSubject(heard.substring(at + marker.length()));
                if (!extracted.isBlank()) {
                    return extracted;
                }
            }
        }
        return "";
    }

    private static String cleanSubject(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.replaceAll("[.!?]+$", "").trim();
        String lower = text.toLowerCase(Locale.ROOT);
        String[] prefixes = {
                "an image of ", "a image of ", "the image of ", "image of ",
                "an picture of ", "a picture of ", "picture of ",
                "an photo of ", "a photo of ", "photo of ",
                "ein bild von ", "ein bild eines ", "ein bild einer ", "ein bild vom ",
                "das bild von ", "das bild eines ",
                "an video of ", "a video of ", "video of ",
                "ein video von ", "ein video ",
                "mir ein bild von ", "mir das bild von "
        };
        for (String prefix : prefixes) {
            if (lower.startsWith(prefix)) {
                return text.substring(prefix.length()).trim();
            }
        }
        if (lower.startsWith("an image ")) {
            return text.substring("an image ".length()).trim();
        }
        if (lower.startsWith("a image ")) {
            return text.substring("a image ".length()).trim();
        }
        if (lower.startsWith("an picture ")) {
            return text.substring("an picture ".length()).trim();
        }
        if (lower.startsWith("a picture ")) {
            return text.substring("a picture ".length()).trim();
        }
        return isBareMediaWord(text) ? "" : text;
    }

    private static boolean isBareMediaWord(String text) {
        String lower = text == null ? "" : text.toLowerCase(Locale.ROOT).trim();
        return lower.equals("image") || lower.equals("an image") || lower.equals("a image")
                || lower.equals("picture") || lower.equals("a picture") || lower.equals("an picture")
                || lower.equals("photo") || lower.equals("a photo")
                || lower.equals("bild") || lower.equals("ein bild") || lower.equals("das bild")
                || lower.equals("video") || lower.equals("a video") || lower.equals("ein video");
    }

    static String requestedModel(String heard) {
        if (heard == null) {
            return "";
        }
        String lower = heard.toLowerCase(Locale.ROOT);
        boolean asks = lower.contains("download") || lower.contains("lade") || lower.contains("fetch");
        if (!asks) {
            return "";
        }
        String[] markers = {"modell ", "model "};
        for (String marker : markers) {
            int at = lower.lastIndexOf(marker);
            if (at >= 0) {
                return heard.substring(at + marker.length()).replaceAll("[.!?]+$", "").trim();
            }
        }
        return "";
    }

    private static String stripControls(String speak) {
        if (speak == null) {
            return "";
        }
        return speak.replaceAll("(?i)\\bACTION:\\s*\\S+", "")
                .replaceAll("(?i)\\bDETAIL:.*", "")
                .replaceAll("\\s{2,}", " ")
                .trim();
    }

    private static boolean needsDetail(CompanionAction action) {
        return action == CompanionAction.GENERATE_IMAGE || action == CompanionAction.GENERATE_VIDEO;
    }

    /** A prompt must contain a real word, not a string of shouted fragments. */
    static boolean usable(String detail) {
        if (detail == null || detail.isBlank()) {
            return false;
        }
        for (String part : detail.trim().split("\\s+")) {
            String letters = part.replaceAll("[^\\p{L}]", "");
            if (letters.length() >= 3 && !letters.equals(letters.toUpperCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private static boolean supports(CompanionAction action, String heard) {
        String lower = heard == null ? "" : heard.toLowerCase(Locale.ROOT);
        return switch (action) {
            case NONE -> true;
            case GENERATE_IMAGE, OPEN_IMAGE_LAB -> wantsImage(heard);
            case GENERATE_VIDEO, OPEN_VIDEO_TAB, OPEN_VIDEO_SETUP -> wantsVideo(heard);
            case START_COMFY -> wantsStart(heard) || lower.contains("comfy");
            case OPEN_GALLERY -> lower.contains("gallery") || lower.contains("galerie") || lower.contains("ausgabe") || lower.contains("output");
            case OPEN_WORKFLOW_HUB -> lower.contains("workflow") || lower.contains("graph") || lower.contains("blueprint") || lower.contains("vorlage");
            case OPEN_SETTINGS, OPEN_PATHS, OPEN_API_KEYS -> lower.contains("setting") || lower.contains("einstell") || lower.contains("path") || lower.contains("ordner") || lower.contains("key");
            case OPEN_DOWNLOADS, OPEN_MODEL_UPDATES -> lower.contains("download") || lower.contains("lade") || lower.contains("model") || lower.contains("modell");
            case OPEN_DASHBOARD -> lower.contains("dashboard") || lower.contains("konsole") || lower.contains("console") || lower.contains("comfy");
            case OPEN_UPDATES, OPEN_SNAPSHOTS, OPEN_STORAGE, SCAN_COMFY, INSTALL_BRIDGE -> false;
            default -> false;
        };
    }

    private static boolean wantsImage(String heard) {
        String lower = heard.toLowerCase(Locale.ROOT);
        return lower.contains("bild") || lower.contains("image") || lower.contains("picture") || lower.contains("foto");
    }

    private static boolean wantsVideo(String heard) {
        String lower = heard.toLowerCase(Locale.ROOT);
        return lower.contains("video") || lower.contains("clip") || lower.contains("film");
    }

    private static boolean wantsStart(String heard) {
        String lower = heard.toLowerCase(Locale.ROOT);
        return lower.contains("start comfy") || lower.contains("starte comfy") || lower.contains("launch comfy");
    }

    private static boolean starts(String line, String prefix) {
        return line.regionMatches(true, 0, prefix, 0, prefix.length());
    }

    private static CompanionAction actionNamed(String name) {
        try {
            return CompanionAction.valueOf(name.toUpperCase(Locale.ROOT).replace(' ', '_'));
        } catch (IllegalArgumentException ex) {
            return CompanionAction.NONE;
        }
    }

    private static String speak(boolean german, CompanionAction action, String fallback) {
        return switch (action) {
            case GENERATE_IMAGE -> german
                    ? "Ich öffne das Image Lab, setze den Prompt und starte die Generierung."
                    : "I'll open Image Lab, set that prompt, and start the generation.";
            case GENERATE_VIDEO -> german
                    ? "Ich öffne den Video Architect und lege die Idee ins Storyfeld."
                    : "I'll open Video Architect and put that idea in the story field.";
            case START_COMFY -> german ? "Ich starte ComfyUI." : "I'll start ComfyUI.";
            default -> fallback == null || fallback.isBlank()
                    ? (german ? "Ich mache das." : "I'll do that.")
                    : fallback;
        };
    }
}
