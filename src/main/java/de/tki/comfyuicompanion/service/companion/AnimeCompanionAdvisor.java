package de.tki.comfyuicompanion.service.companion;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns a setup snapshot into German hints. Pure: no I/O, no secrets, no Swing.
 */
public final class AnimeCompanionAdvisor {

    public List<CompanionHint> evaluate(CompanionSnapshot snapshot, CompanionSnoozeStore snooze, long nowEpochMs) {
        if (snapshot == null) {
            return List.of();
        }
        Map<String, CompanionHint> unique = new LinkedHashMap<>();
        for (CompanionHint hint : collect(snapshot)) {
            if (snooze != null && snooze.isSnoozed(hint.id(), nowEpochMs)) {
                continue;
            }
            unique.putIfAbsent(hint.id(), hint);
        }
        return List.copyOf(unique.values());
    }

    private List<CompanionHint> collect(CompanionSnapshot snapshot) {
        List<CompanionHint> hints = new ArrayList<>();
        if (!snapshot.comfyInstalled()) {
            hints.add(hint("comfy-missing", CompanionMood.WARNING,
                    "ComfyUI fehlt noch",
                    "Ich finde keine ComfyUI-Installation mit main.py. Ohne sie kann ich nichts rendern lassen.",
                    "Einstellungen öffnen", CompanionAction.OPEN_SETTINGS));
        } else if (!snapshot.comfyUrlExplicit()) {
            hints.add(hint("comfy-url-missing", CompanionMood.WARNING,
                    "Adresse noch leer",
                    "Die ComfyUI-Adresse ist noch nicht gesetzt. Der übliche Platz ist 127.0.0.1:8188.",
                    "Einstellungen öffnen", CompanionAction.OPEN_SETTINGS));
        } else if (!snapshot.comfyUrlLoopback()) {
            hints.add(hint("comfy-url-not-loopback", CompanionMood.WARNING,
                    "Nur dieser Rechner",
                    "Ich spreche ComfyUI nur auf dem Loopback an, zum Beispiel 127.0.0.1:8188. Eine andere Adresse lasse ich bewusst liegen.",
                    "Adresse korrigieren", CompanionAction.OPEN_SETTINGS));
        } else if (!snapshot.comfyReachable()) {
            String where = snapshot.comfyEndpoint().isBlank() ? "127.0.0.1:8188" : snapshot.comfyEndpoint();
            hints.add(hint("comfy-unreachable", CompanionMood.WARNING,
                    "ComfyUI antwortet nicht",
                    "Die Installation ist da, aber " + where + " antwortet gerade nicht. Ein Start oder ein kurzer Scan klärt das.",
                    "Verbindung prüfen", CompanionAction.SCAN_COMFY));
        }

        if (snapshot.comfyInstalled() && snapshot.bridgeState() == CompanionBridgeState.MISSING) {
            hints.add(hint("bridge-missing", CompanionMood.WARNING,
                    "Bridge fehlt",
                    "Die Companion-Bridge liegt noch nicht in custom_nodes. Dann kann ComfyUI mich nicht erreichen.",
                    "Bridge installieren", CompanionAction.INSTALL_BRIDGE));
        } else if (snapshot.comfyInstalled() && snapshot.bridgeState() == CompanionBridgeState.OUTDATED) {
            hints.add(hint("bridge-outdated", CompanionMood.WARNING,
                    "Bridge ist veraltet",
                    "Die alte Bridge schickt keinen Bearer-Token und bekommt deshalb 401. Ich kann die aktuelle Bridge darüberlegen.",
                    "Bridge erneuern", CompanionAction.INSTALL_BRIDGE));
        }

        if (snapshot.videoArchitectEnabled() && !snapshot.missingVideoModels().isEmpty()) {
            hints.add(hint("video-models-missing", CompanionMood.THINKING,
                    "Video-Gewichte fehlen",
                    "Für den Video Architect fehlen noch: " + String.join(", ", snapshot.missingVideoModels()) + ".",
                    "Zum Download Manager", CompanionAction.OPEN_DOWNLOADS));
        }
        if (snapshot.videoArchitectEnabled() && !snapshot.missingCustomNodes().isEmpty()) {
            hints.add(hint("video-nodes-missing", CompanionMood.THINKING,
                    "Custom Nodes fehlen",
                    "Dem Video Architect fehlen noch: " + String.join(", ", snapshot.missingCustomNodes()) + ".",
                    "Nodes einrichten", CompanionAction.OPEN_VIDEO_SETUP));
        }

        if (!snapshot.settingsConfigured()) {
            hints.add(hint("settings-unconfigured", CompanionMood.THINKING,
                    "Pfade sind noch leer",
                    "ComfyUI-Ordner oder Modellordner ist noch nicht gesetzt. Danach weiß ich, wo ich suchen soll.",
                    "Pfade öffnen", CompanionAction.OPEN_PATHS));
        }
        if (!snapshot.gitAvailable()) {
            hints.add(hint("github-missing", CompanionMood.WARNING,
                    "GitHub-Verbindung fehlt",
                    "Git ist nicht installiert oder nicht im PATH. Damit hole ich ComfyUI und Custom Nodes von GitHub.",
                    "Einstellungen öffnen", CompanionAction.OPEN_SETTINGS));
        }
        if (!snapshot.huggingFaceTokenPresent()) {
            hints.add(hint("huggingface-missing", CompanionMood.THINKING,
                    "Hugging Face fehlt",
                    "Ohne Hugging-Face-Token bleiben gegatete Modelle zu. Den Token lege ich nur in den Tresor, nie in einen Prompt.",
                    "Token eintragen", CompanionAction.OPEN_API_KEYS));
        }
        if (!snapshot.missingApiKeyProviders().isEmpty()) {
            hints.add(hint("api-keys-missing", CompanionMood.THINKING,
                    "API-Schlüssel fehlen",
                    "Für " + String.join(" und ", snapshot.missingApiKeyProviders()) + " ist noch kein Schlüssel hinterlegt.",
                    "Schlüssel öffnen", CompanionAction.OPEN_API_KEYS));
        }
        return hints;
    }

    private static CompanionHint hint(String id, CompanionMood mood, String title, String message,
                                      String actionLabel, CompanionAction action) {
        return new CompanionHint(id, mood, title, message, actionLabel, action, false);
    }
}
