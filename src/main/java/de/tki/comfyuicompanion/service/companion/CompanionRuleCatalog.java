package de.tki.comfyuicompanion.service.companion;

import de.tki.comfyuicompanion.service.pipeline.quality.VideoHardwareTier;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Every suggestion Pixel can rank. Conditions read only a {@link SetupSnapshot}.
 */
public final class CompanionRuleCatalog {

    public record Rule(String id, String category, int score, Predicate<SetupSnapshot> matches, HintText text) {
    }

    public record HintText(CompanionMood mood, String title, String message, String actionLabel, CompanionAction action) {
    }

    private CompanionRuleCatalog() {
    }

    public static List<Rule> rules() {
        List<Rule> rules = new ArrayList<>();
        blockers(rules);
        onboarding(rules);
        hardware(rules);
        models(rules);
        nodes(rules);
        workflows(rules);
        settings(rules);
        performance(rules);
        return List.copyOf(rules);
    }

    public static int score(int severity, int impact, int relevance, int confidence) {
        return severity * impact * relevance * confidence;
    }

    private static void blockers(List<Rule> rules) {
        rules.add(rule("comfy-missing", "Blocker", score(5, 5, 5, 5),
                s -> !s.comfyInstalled,
                new HintText(CompanionMood.WARNING, "ComfyUI fehlt noch",
                        "Ich finde keine ComfyUI-Installation mit main.py. Ohne sie kann ich nichts rendern lassen.",
                        "Einstellungen öffnen", CompanionAction.OPEN_SETTINGS)));
        rules.add(rule("comfy-url-missing", "Blocker", score(5, 5, 5, 5),
                s -> s.comfyInstalled && !s.comfyUrlExplicit,
                new HintText(CompanionMood.WARNING, "Adresse noch leer",
                        "Die ComfyUI-Adresse ist noch nicht gesetzt. Der übliche Platz ist 127.0.0.1:8188.",
                        "Einstellungen öffnen", CompanionAction.OPEN_SETTINGS)));
        rules.add(rule("comfy-url-not-loopback", "Blocker", score(5, 5, 5, 5),
                s -> s.comfyInstalled && s.comfyUrlExplicit && !s.comfyUrlLoopback,
                new HintText(CompanionMood.WARNING, "Nur dieser Rechner",
                        "Ich spreche ComfyUI nur auf dem Loopback an, zum Beispiel 127.0.0.1:8188. Eine andere Adresse lasse ich bewusst liegen.",
                        "Adresse korrigieren", CompanionAction.OPEN_SETTINGS)));
        rules.add(rule("comfy-unreachable", "Blocker", score(5, 5, 5, 5),
                s -> s.comfyInstalled && s.comfyUrlExplicit && s.comfyUrlLoopback && !s.comfyReachable && s.comfyLaunchAttempted,
                new HintText(CompanionMood.WARNING, "ComfyUI antwortet nicht",
                        "ComfyUI wurde gestartet, aber 127.0.0.1:8188 antwortet nicht. Die Konsole oder ein kurzer Scan zeigt, woran es liegt.",
                        "Verbindung prüfen", CompanionAction.SCAN_COMFY)));
        rules.add(rule("bridge-missing", "Blocker", score(5, 4, 5, 5),
                s -> s.comfyInstalled && s.bridgeState == CompanionBridgeState.MISSING,
                new HintText(CompanionMood.WARNING, "Bridge fehlt",
                        "Die Companion-Bridge liegt noch nicht in custom_nodes. Dann kann ComfyUI mich nicht erreichen.",
                        "Bridge installieren", CompanionAction.INSTALL_BRIDGE)));
        rules.add(rule("bridge-outdated", "Blocker", score(5, 5, 5, 5),
                s -> s.comfyInstalled && s.bridgeState == CompanionBridgeState.OUTDATED,
                new HintText(CompanionMood.WARNING, "Bridge ist veraltet",
                        "Die alte Bridge schickt keinen Bearer-Token und bekommt deshalb 401. Ich kann die aktuelle Bridge darüberlegen.",
                        "Bridge erneuern", CompanionAction.INSTALL_BRIDGE)));
        rules.add(rule("settings-unconfigured", "Blocker", score(5, 4, 5, 5),
                s -> !s.settingsConfigured,
                new HintText(CompanionMood.THINKING, "Pfade sind noch leer",
                        "ComfyUI-Ordner oder Modellordner ist noch nicht gesetzt. Danach weiß ich, wo ich suchen soll.",
                        "Pfade öffnen", CompanionAction.OPEN_PATHS)));
        rules.add(rule("github-missing", "Blocker", score(5, 4, 5, 5),
                s -> !s.gitAvailable,
                new HintText(CompanionMood.WARNING, "GitHub-Verbindung fehlt",
                        "Git ist nicht installiert oder nicht im PATH. Damit hole ich ComfyUI und Custom Nodes von GitHub.",
                        "Einstellungen öffnen", CompanionAction.OPEN_SETTINGS)));
    }

    private static void onboarding(List<Rule> rules) {
        rules.add(rule("onboard-install", "Einstieg", score(4, 5, 5, 5),
                s -> is(s.firstRun) && !s.comfyInstalled,
                new HintText(CompanionMood.HAPPY, "Erster Schritt",
                        "Als Erstes brauchen wir ComfyUI. Danach kommen Pfade, Bridge und Schlüssel.",
                        "Einstellungen öffnen", CompanionAction.OPEN_SETTINGS)));
        rules.add(rule("onboard-paths", "Einstieg", score(4, 4, 5, 5),
                s -> is(s.firstRun) && s.comfyInstalled && !s.settingsConfigured,
                new HintText(CompanionMood.THINKING, "Pfade als Nächstes",
                        "ComfyUI ist da. Als Nächstes den Modellordner festlegen, sonst finde ich die Gewichte nicht.",
                        "Pfade öffnen", CompanionAction.OPEN_PATHS)));
        rules.add(rule("onboard-bridge", "Einstieg", score(4, 4, 5, 5),
                s -> is(s.firstRun) && s.comfyInstalled && s.bridgeState == CompanionBridgeState.MISSING,
                new HintText(CompanionMood.THINKING, "Dann die Bridge",
                        "Ohne Bridge kann das Fenster in ComfyUI mich nicht rufen. Die Installation liegt unter Einstellungen.",
                        "Bridge installieren", CompanionAction.INSTALL_BRIDGE)));
        rules.add(rule("onboard-keys", "Einstieg", score(3, 3, 4, 5),
                s -> is(s.firstRun) && !s.huggingFaceTokenPresent,
                new HintText(CompanionMood.THINKING, "Schlüssel später",
                        "Wenn die Grundlage steht, trägt der Hugging-Face-Token gegatete Modelle frei. Den lege ich nur in den Tresor.",
                        "Token eintragen", CompanionAction.OPEN_API_KEYS)));
        rules.add(rule("onboard-hub", "Einstieg", score(3, 3, 4, 4),
                s -> is(s.firstRun) && s.comfyInstalled && s.comfyReachable && Boolean.FALSE.equals(s.workflowHubEnabled),
                new HintText(CompanionMood.HAPPY, "Workflow Hub ansehen",
                        "Im Workflow Hub liegen Blueprints und der Vault. Ein guter nächster Blick, wenn ComfyUI schon antwortet.",
                        "Workflow Hub", CompanionAction.OPEN_WORKFLOW_HUB)));
    }

    private static void hardware(List<Rule> rules) {
        rules.add(rule("hw-cpu-video", "Hardware", score(5, 5, 5, 5),
                s -> is(s.cpuOnly) && s.videoArchitectEnabled,
                new HintText(CompanionMood.WARNING, "Video braucht eine GPU",
                        "Auf der CPU bleibt der Video Architect bei einem Standbild. Das CPU-Profil verhindert einen langen Fehlversuch.",
                        "Video Architect", CompanionAction.OPEN_VIDEO_TAB)));
        rules.add(rule("hw-cpu-image-still", "Hardware", score(3, 3, 4, 4),
                s -> is(s.cpuOnly) && Boolean.TRUE.equals(s.imageLabEnabled),
                new HintText(CompanionMood.THINKING, "Bild statt Clip",
                        "Ohne GPU ist ein einzelnes SDXL-Bild im Image Lab der ehrliche Weg. Video-Diffusion lasse ich dann aus.",
                        "Image Lab", CompanionAction.OPEN_IMAGE_LAB)));
        rules.add(rule("hw-8gb-profile", "Hardware", score(5, 5, 5, 5),
                s -> vram(s) > 0 && vram(s) <= 10 && s.videoArchitectEnabled
                        && s.selectedVideoTier != VideoHardwareTier.LOW_VRAM
                        && s.selectedVideoTier != VideoHardwareTier.CPU_ONLY,
                new HintText(CompanionMood.WARNING, "Profil unter 12 GB",
                        "Mit etwa 8 GB VRAM passt Wan 2.2 5B nicht. Im Video Architect das Profil unter 12 GB wählen, Basis 1.3B, Refine aus.",
                        "Video Architect", CompanionAction.OPEN_VIDEO_TAB)));
        rules.add(rule("hw-8gb-fp8", "Hardware", score(4, 4, 5, 4),
                s -> vram(s) > 0 && vram(s) <= 10 && Boolean.FALSE.equals(s.fp8Weights) && Boolean.TRUE.equals(s.bf16Weights),
                new HintText(CompanionMood.THINKING, "FP8 statt BF16",
                        "BF16 ist auf 8 GB schnell zu groß. Eine FP8-Variante lässt mehr Luft fürs Sampling.",
                        "Zum Download Manager", CompanionAction.OPEN_DOWNLOADS)));
        rules.add(rule("hw-8gb-no-refine", "Hardware", score(4, 4, 5, 4),
                s -> vram(s) > 0 && vram(s) <= 10 && s.videoArchitectEnabled && Boolean.TRUE.equals(s.refineStageEnabled),
                new HintText(CompanionMood.WARNING, "Refine auslassen",
                        "Der Refine-Durchgang braucht das große Modell ein zweites Mal. Unter 12 GB lasse ich ihn aus.",
                        "Video Architect", CompanionAction.OPEN_VIDEO_TAB)));
        rules.add(rule("hw-12gb-profile", "Hardware", score(4, 4, 5, 4),
                s -> vram(s) >= 11 && vram(s) <= 13 && s.videoArchitectEnabled
                        && s.selectedVideoTier == VideoHardwareTier.STANDARD_16GB,
                new HintText(CompanionMood.THINKING, "Knapp unter 16 GB",
                        "12 GB reichen für die 1.3B-Basis und Upscale, nicht sicher für FastWan plus Refine. Profil unter 12 GB ist der ruhigere Weg.",
                        "Video Architect", CompanionAction.OPEN_VIDEO_TAB)));
        rules.add(rule("hw-16gb-profile", "Hardware", score(4, 5, 5, 5),
                s -> vram(s) >= 14 && vram(s) <= 20 && s.videoArchitectEnabled
                        && s.selectedVideoTier != null && s.selectedVideoTier != VideoHardwareTier.STANDARD_16GB,
                new HintText(CompanionMood.HAPPY, "16-GB-Profil passt",
                        "Deine Karte trägt FastWan 5B, RealESRGAN x2, RIFE und einen leichten Refine. Im Video Architect das Profil 16 GB GPU wählen.",
                        "Video Architect", CompanionAction.OPEN_VIDEO_TAB)));
        rules.add(rule("hw-16gb-tiled", "Hardware", score(3, 4, 4, 4),
                s -> vram(s) >= 14 && vram(s) <= 20 && s.videoArchitectEnabled && Boolean.FALSE.equals(s.tiledVaeEnabled),
                new HintText(CompanionMood.THINKING, "Tiled VAE an",
                        "VAEDecodeTiled fängt den Speicherstoß am Ende des Clips ab. Auf 16 GB lasse ich das an.",
                        "Video Architect", CompanionAction.OPEN_VIDEO_TAB)));
        rules.add(rule("hw-16gb-offload", "Hardware", score(3, 4, 4, 4),
                s -> vram(s) >= 8 && vram(s) <= 20 && s.videoArchitectEnabled && Boolean.FALSE.equals(s.clipOffloadEnabled),
                new HintText(CompanionMood.THINKING, "CLIP auf die CPU",
                        "Der Text-Encoder darf auf die CPU. Dann bleibt der Grafikspeicher fürs Video-Modell.",
                        "Video Architect", CompanionAction.OPEN_VIDEO_TAB)));
        rules.add(rule("hw-low-disk", "Hardware", score(5, 4, 5, 5),
                s -> s.freeDiskMb != null && s.freeDiskMb < 8_192,
                new HintText(CompanionMood.WARNING, "Platte wird eng",
                        "Weniger als 8 GB frei. Große Gewichte würde ich jetzt nicht laden, sonst bricht der Download mittendrin ab.",
                        "Speicher prüfen", CompanionAction.OPEN_STORAGE)));
        rules.add(rule("hw-low-ram", "Hardware", score(3, 3, 4, 4),
                s -> s.ramGb != null && s.ramGb > 0 && s.ramGb < 12,
                new HintText(CompanionMood.THINKING, "Arbeitsspeicher knapp",
                        "Mit 16 GB RAM oder weniger Offloading und kleinere Batches. Sonst lagert das System und alles wird zäh.",
                        "Dashboard", CompanionAction.OPEN_DASHBOARD)));
        rules.add(rule("hw-batch-high", "Hardware", score(3, 3, 4, 3),
                s -> s.batchSize != null && s.batchSize > 1 && vram(s) > 0 && vram(s) <= 16,
                new HintText(CompanionMood.THINKING, "Batch auf 1",
                        "Mehr als ein Bild gleichzeitig ist auf dieser Karte der schnellste Weg in einen Speicherfehler. Batch 1 ist sicher.",
                        "Image Lab", CompanionAction.OPEN_IMAGE_LAB)));
    }

    private static void models(List<Rule> rules) {
        rules.add(rule("video-models-missing", "Modelle", score(4, 5, 5, 5),
                s -> s.videoArchitectEnabled && !s.missingVideoModels.isEmpty(),
                new HintText(CompanionMood.THINKING, "Video-Gewichte fehlen",
                        "Für den Video Architect fehlen noch Gewichte wie FastWan, UMT5, die Wan-VAE oder RealESRGAN.",
                        "Zum Download Manager", CompanionAction.OPEN_DOWNLOADS)));
        rules.add(rule("model-vae", "Modelle", score(4, 4, 5, 4),
                s -> Boolean.FALSE.equals(s.hasVae) && (s.videoArchitectEnabled || Boolean.TRUE.equals(s.imageLabEnabled)),
                new HintText(CompanionMood.THINKING, "VAE fehlt",
                        "Ohne VAE bleibt das Bild latent. Fürs genutzte Labor die passende VAE in den VAE-Ordner legen.",
                        "Zum Download Manager", CompanionAction.OPEN_DOWNLOADS)));
        rules.add(rule("model-text-encoder", "Modelle", score(4, 4, 5, 4),
                s -> Boolean.FALSE.equals(s.hasTextEncoder) && (s.videoArchitectEnabled || Boolean.TRUE.equals(s.imageLabEnabled)),
                new HintText(CompanionMood.THINKING, "Text-Encoder fehlt",
                        "CLIP oder UMT5 fehlt. Dann versteht das Modell den Prompt nicht, auch wenn das Hauptgewicht da ist.",
                        "Zum Download Manager", CompanionAction.OPEN_DOWNLOADS)));
        rules.add(rule("model-upscaler", "Modelle", score(3, 4, 4, 4),
                s -> Boolean.FALSE.equals(s.hasUpscaler) && s.videoArchitectEnabled,
                new HintText(CompanionMood.THINKING, "Upscaler fehlt",
                        "RealESRGAN x2 liegt noch nicht unter upscale_models. Ohne ihn bleibt der zweite Qualitätsdurchgang aus.",
                        "Zum Download Manager", CompanionAction.OPEN_DOWNLOADS)));
        rules.add(rule("model-fp8-missing", "Modelle", score(4, 4, 4, 4),
                s -> vram(s) > 0 && vram(s) <= 12 && Boolean.FALSE.equals(s.fp8Weights),
                new HintText(CompanionMood.THINKING, "FP8-Gewicht holen",
                        "Auf bis zu 12 GB ist FP8 der Gewichtstyp, der noch neben dem Sampling Platz lässt.",
                        "Zum Download Manager", CompanionAction.OPEN_DOWNLOADS)));
        rules.add(rule("model-duplicates", "Modelle", score(3, 4, 4, 4),
                s -> s.duplicateModelCount != null && s.duplicateModelCount > 0,
                new HintText(CompanionMood.THINKING, "Doppelte Gewichte",
                        "Es gibt doppelte Modelldateien. Der Speicher-Optimierer kann die Kopien zeigen, bevor die Platte vollläuft.",
                        "Speicher prüfen", CompanionAction.OPEN_STORAGE)));
        rules.add(rule("model-unused-large", "Modelle", score(2, 4, 3, 3),
                s -> s.unusedLargeModelCount != null && s.unusedLargeModelCount > 0,
                new HintText(CompanionMood.THINKING, "Große Dateien ungenutzt",
                        "Einige große Modelle wurden länger nicht gebraucht. Archivieren schafft Platz für das, was du wirklich startest.",
                        "Speicher prüfen", CompanionAction.OPEN_STORAGE)));
        rules.add(rule("model-extra-paths", "Modelle", score(3, 3, 4, 4),
                s -> Boolean.FALSE.equals(s.extraPathsConfigured) && s.settingsConfigured,
                new HintText(CompanionMood.THINKING, "Modellordner bündeln",
                        "extra_model_paths hält Archiv und ComfyUI-Ordner zusammen. Sonst sucht ComfyUI nur im eigenen models-Ordner.",
                        "Pfade öffnen", CompanionAction.OPEN_PATHS)));
        rules.add(rule("model-sdxl", "Modelle", score(3, 3, 4, 4),
                s -> Boolean.TRUE.equals(s.imageLabEnabled) && Boolean.FALSE.equals(s.hasSdxl),
                new HintText(CompanionMood.THINKING, "SDXL fürs Image Lab",
                        "Im Image Lab fehlt noch ein SDXL-Checkpoint. Damit sind die mitgelieferten Bildvorlagen startklar.",
                        "Zum Download Manager", CompanionAction.OPEN_DOWNLOADS)));
        rules.add(rule("model-flux-16gb", "Modelle", score(2, 3, 3, 3),
                s -> vram(s) >= 16 && Boolean.TRUE.equals(s.imageLabEnabled) && Boolean.TRUE.equals(s.hasSdxl) && Boolean.FALSE.equals(s.hasFlux),
                new HintText(CompanionMood.HAPPY, "Flux als Nächstes",
                        "16 GB tragen auch Flux. Wenn SDXL sitzt, ist das die sinnvolle nächste Bildqualität.",
                        "Zum Download Manager", CompanionAction.OPEN_DOWNLOADS)));
        rules.add(rule("model-updates", "Modelle", score(2, 3, 3, 3),
                s -> Boolean.TRUE.equals(s.comfyUpdateAvailable) && s.settingsConfigured,
                new HintText(CompanionMood.IDLE, "Modellstände prüfen",
                        "Im Dashboard kann ich nach neueren Modellversionen sehen, ohne etwas automatisch zu ersetzen.",
                        "Modelle prüfen", CompanionAction.OPEN_MODEL_UPDATES)));
    }

    private static void nodes(List<Rule> rules) {
        rules.add(rule("video-nodes-missing", "Nodes", score(4, 5, 5, 5),
                s -> s.videoArchitectEnabled && !s.missingCustomNodes.isEmpty(),
                new HintText(CompanionMood.THINKING, "Custom Nodes fehlen",
                        "Dem Video Architect fehlen noch Video Helper Suite oder Frame Interpolation.",
                        "Nodes einrichten", CompanionAction.OPEN_VIDEO_SETUP)));
        rules.add(rule("nodes-workflow-missing", "Nodes", score(4, 4, 5, 4),
                s -> s.missingWorkflowNodeCount != null && s.missingWorkflowNodeCount > 0,
                new HintText(CompanionMood.WARNING, "Workflow unvollständig",
                        "Im letzten Workflow fehlen Custom Nodes. Die lassen sich aus dem Image Lab nachinstallieren.",
                        "Image Lab", CompanionAction.OPEN_IMAGE_LAB)));
        rules.add(rule("nodes-outdated", "Nodes", score(3, 3, 4, 3),
                s -> Boolean.TRUE.equals(s.nodesOutdated),
                new HintText(CompanionMood.THINKING, "Nodes sind alt",
                        "Es gibt neuere Custom Nodes. Vor dem Update einen Snapshot nehmen, dann kann ich zurückrollen.",
                        "Updates öffnen", CompanionAction.OPEN_UPDATES)));
        rules.add(rule("nodes-conflict", "Nodes", score(4, 4, 4, 3),
                s -> Boolean.TRUE.equals(s.nodeConflict),
                new HintText(CompanionMood.WARNING, "Nodes beißen sich",
                        "Zwei Erweiterungen melden denselben Node. Ein Snapshot und dann die ältere Kopie entfernen entspannt das.",
                        "Snapshots", CompanionAction.OPEN_SNAPSHOTS)));
        rules.add(rule("nodes-snapshot-before-update", "Nodes", score(2, 3, 4, 4),
                s -> s.comfyInstalled && Boolean.FALSE.equals(s.nodeSnapshotPresent),
                new HintText(CompanionMood.THINKING, "Snapshot fehlt",
                        "Noch kein Snapshot der Custom Nodes. Den lege ich an, bevor das nächste Update die Umgebung verändert.",
                        "Snapshots", CompanionAction.OPEN_SNAPSHOTS)));
    }

    private static void workflows(List<Rule> rules) {
        rules.add(rule("enable-image-lab", "Workflow", score(3, 3, 4, 4),
                s -> Boolean.FALSE.equals(s.imageLabEnabled) && s.comfyReachable,
                new HintText(CompanionMood.HAPPY, "Image Lab ist aus",
                        "Das Image Lab kann Prompts schicken und Bilder zurückholen. Einschalten geht in den Einstellungen.",
                        "Einstellungen öffnen", CompanionAction.OPEN_SETTINGS)));
        rules.add(rule("enable-video-16gb", "Workflow", score(3, 4, 4, 4),
                s -> !s.videoArchitectEnabled && vram(s) >= 14 && s.comfyReachable,
                new HintText(CompanionMood.HAPPY, "Video Architect passt",
                        "Mit 16 GB ist der Video Architect der vorgesehene Weg für FastWan. Er ist gerade ausgeschaltet.",
                        "Einstellungen öffnen", CompanionAction.OPEN_SETTINGS)));
        rules.add(rule("enable-workflow-hub", "Workflow", score(2, 3, 3, 4),
                s -> Boolean.FALSE.equals(s.workflowHubEnabled) && s.comfyReachable,
                new HintText(CompanionMood.HAPPY, "Workflow Hub aus",
                        "Blueprints und der Vault liegen im Workflow Hub. Dort finde ich Vorlagen, ohne einen Prompt neu zu tippen.",
                        "Einstellungen öffnen", CompanionAction.OPEN_SETTINGS)));
        rules.add(rule("prompt-camera", "Workflow", score(2, 3, 4, 3),
                s -> Boolean.TRUE.equals(s.recentPromptWeak),
                new HintText(CompanionMood.THINKING, "Prompt schärfen",
                        "Der letzte Prompt nennt weder Kamera noch Licht noch eine Bewegung. Ein Satz dazu hilft mehr als mehr Adjektive.",
                        "Image Lab", CompanionAction.OPEN_IMAGE_LAB)));
        rules.add(rule("negative-empty", "Workflow", score(2, 2, 3, 4),
                s -> Boolean.TRUE.equals(s.negativePromptEmpty) && (s.videoArchitectEnabled || Boolean.TRUE.equals(s.imageLabEnabled)),
                new HintText(CompanionMood.THINKING, "Negativprompt leer",
                        "Ein kurzer Negativprompt gegen Unschärfe und Extra-Finger reicht. Lang muss er nicht sein.",
                        "Image Lab", CompanionAction.OPEN_IMAGE_LAB)));
        rules.add(rule("cfg-wan", "Workflow", score(3, 4, 5, 4),
                s -> s.videoArchitectEnabled && Boolean.TRUE.equals(s.cfgTooHighForVideo),
                new HintText(CompanionMood.WARNING, "CFG für Wan senken",
                        "Wan und FastWan wollen CFG um 1. Ein hoher CFG-Wert macht den Clip hart und unruhig.",
                        "Video Architect", CompanionAction.OPEN_VIDEO_TAB)));
        rules.add(rule("steps-fastwan", "Workflow", score(2, 3, 4, 4),
                s -> s.videoArchitectEnabled && Boolean.TRUE.equals(s.stepsTooHighForFastWan) && vram(s) >= 14,
                new HintText(CompanionMood.THINKING, "Schritte sparen",
                        "FastWan ist auf etwa 8 Schritte ausgelegt. Deutlich mehr kostet Zeit und bringt auf 16 GB wenig.",
                        "Video Architect", CompanionAction.OPEN_VIDEO_TAB)));
        rules.add(rule("upscale-off-16gb", "Workflow", score(3, 3, 4, 4),
                s -> vram(s) >= 14 && s.videoArchitectEnabled && Boolean.FALSE.equals(s.upscaleStageEnabled),
                new HintText(CompanionMood.HAPPY, "Upscale einschalten",
                        "Auf 16 GB darf nach der Basis RealESRGAN x2 laufen. Der Clip wird schärfer, ohne das Basis-Modell größer zu machen.",
                        "Video Architect", CompanionAction.OPEN_VIDEO_TAB)));
        rules.add(rule("refine-off-16gb", "Workflow", score(2, 3, 4, 4),
                s -> vram(s) >= 14 && vram(s) <= 20 && s.videoArchitectEnabled && Boolean.FALSE.equals(s.refineStageEnabled),
                new HintText(CompanionMood.HAPPY, "Leichter Refine",
                        "Nach Upscale und RIFE reicht ein Refine mit Denoise 0,35. Der hält die Bewegung und legt Details nach.",
                        "Video Architect", CompanionAction.OPEN_VIDEO_TAB)));
        rules.add(rule("refine-on-low-vram", "Workflow", score(4, 4, 5, 4),
                s -> vram(s) > 0 && vram(s) <= 12 && Boolean.TRUE.equals(s.refineStageEnabled),
                new HintText(CompanionMood.WARNING, "Refine ist zu schwer",
                        "Unter 12 GB den Refine auslassen. Sonst lädt das große Modell ein zweites Mal und der Speicher reicht nicht.",
                        "Video Architect", CompanionAction.OPEN_VIDEO_TAB)));
        rules.add(rule("interpolate-off", "Workflow", score(2, 3, 3, 4),
                s -> vram(s) >= 12 && s.videoArchitectEnabled && Boolean.FALSE.equals(s.interpolateStageEnabled),
                new HintText(CompanionMood.HAPPY, "RIFE fehlt im Plan",
                        "Frame Interpolation verdoppelt die Bilder pro Sekunde, nachdem die Basis fertig ist. Auf dieser Karte passt das.",
                        "Video Architect", CompanionAction.OPEN_VIDEO_TAB)));
        rules.add(rule("vault-workflows-empty", "Workflow", score(2, 2, 3, 3),
                s -> Boolean.TRUE.equals(s.workflowHubEnabled) && Boolean.TRUE.equals(s.savedWorkflowsEmpty),
                new HintText(CompanionMood.HAPPY, "Vault ist leer",
                        "Im Workflow Hub kannst du einen Blueprint in den Vault legen. Dann ist der nächste Start kein leeres Feld.",
                        "Workflow Hub", CompanionAction.OPEN_WORKFLOW_HUB)));
    }

    private static void settings(List<Rule> rules) {
        rules.add(rule("huggingface-missing", "Einstellungen", score(3, 4, 4, 5),
                s -> !s.huggingFaceTokenPresent && !s.missingVideoModels.isEmpty(),
                new HintText(CompanionMood.THINKING, "Hugging Face fehlt",
                        "Ohne Hugging-Face-Token bleiben gegatete Modelle zu. Den Token lege ich nur in den Tresor, nie in einen Prompt.",
                        "Token eintragen", CompanionAction.OPEN_API_KEYS)));
        rules.add(rule("api-keys-missing", "Einstellungen", score(3, 4, 5, 5),
                s -> !s.missingApiKeyProviders.isEmpty(),
                new HintText(CompanionMood.THINKING, "API-Schlüssel fehlen",
                        "Für einen gewählten Anbieter ist noch kein Schlüssel hinterlegt.",
                        "Schlüssel öffnen", CompanionAction.OPEN_API_KEYS)));
        rules.add(rule("vault-missing", "Einstellungen", score(3, 3, 4, 4),
                s -> Boolean.FALSE.equals(s.vaultPresent) && s.comfyReachable,
                new HintText(CompanionMood.THINKING, "Tresor fehlt",
                        "Der verschlüsselte Tresor hält Schlüssel und Bridge-Token. Ohne ihn liegen Zugangsdaten nur lose herum.",
                        "Einstellungen öffnen", CompanionAction.OPEN_SETTINGS)));
        rules.add(rule("bridge-token-missing", "Einstellungen", score(4, 4, 5, 4),
                s -> s.comfyInstalled && s.bridgeState == CompanionBridgeState.CURRENT && Boolean.FALSE.equals(s.bridgeTokenPresent),
                new HintText(CompanionMood.WARNING, "Bridge-Token leer",
                        "Die Bridge ist da, aber ohne Token antwortet die lokale API mit 401. Den Token setzt die App im Tresor.",
                        "Einstellungen öffnen", CompanionAction.OPEN_SETTINGS)));
        rules.add(rule("autoupdate-off", "Einstellungen", score(2, 2, 3, 3),
                s -> Boolean.FALSE.equals(s.autoUpdateEnabled) && s.comfyInstalled,
                new HintText(CompanionMood.IDLE, "Updates nicht prüfen",
                        "Die Update-Prüfung für ComfyUI und Nodes ist aus. Einschalten zeigt nur an, was neu ist.",
                        "Updates öffnen", CompanionAction.OPEN_UPDATES)));
        rules.add(rule("logs-large", "Einstellungen", score(2, 2, 3, 3),
                s -> Boolean.TRUE.equals(s.logsLarge),
                new HintText(CompanionMood.IDLE, "Protokoll ist groß",
                        "Das Konsolenprotokoll ist angewachsen. Auf dem Dashboard kann ich es im Blick behalten und bei Bedarf leeren.",
                        "Dashboard", CompanionAction.OPEN_DASHBOARD)));
    }

    private static void performance(List<Rule> rules) {
        rules.add(rule("recent-oom", "Pflege", score(5, 5, 5, 4),
                s -> Boolean.TRUE.equals(s.recentOom),
                new HintText(CompanionMood.WARNING, "Speicher war voll",
                        "Der letzte Lauf ist am Grafikspeicher gescheitert. Kleinere Auflösung, FP8 oder Tiled VAE sind die bekannten Auswege.",
                        "Video Architect", CompanionAction.OPEN_VIDEO_TAB)));
        rules.add(rule("comfy-update", "Pflege", score(3, 3, 4, 4),
                s -> Boolean.TRUE.equals(s.comfyUpdateAvailable),
                new HintText(CompanionMood.HAPPY, "ComfyUI ist aktualisierbar",
                        "Für ComfyUI oder Nodes gibt es neue Commits. Vorher einen Snapshot, dann das Update aus dem Dashboard.",
                        "Updates öffnen", CompanionAction.OPEN_UPDATES)));
        rules.add(rule("app-update", "Pflege", score(2, 3, 3, 3),
                s -> Boolean.TRUE.equals(s.appUpdateAvailable),
                new HintText(CompanionMood.HAPPY, "Companion-Update",
                        "Für diese App gibt es eine neuere Fassung. Das Dashboard zeigt den Stand.",
                        "Dashboard", CompanionAction.OPEN_DASHBOARD)));
        rules.add(rule("output-large", "Pflege", score(2, 3, 3, 4),
                s -> s.outputFolderMb != null && s.outputFolderMb > 20_000,
                new HintText(CompanionMood.THINKING, "Ausgabeordner ist voll",
                        "Der Ausgabeordner ist über 20 GB. Alte Bilder und Clips kannst du in der Gallery sichten.",
                        "Gallery öffnen", CompanionAction.OPEN_GALLERY)));
        rules.add(rule("temp-large", "Pflege", score(2, 3, 3, 3),
                s -> s.tempFolderMb != null && s.tempFolderMb > 5_000,
                new HintText(CompanionMood.THINKING, "Cache aufräumen",
                        "Temporäre Dateien belegen mehrere Gigabyte. Der Speicher-Optimierer zeigt, was weg kann.",
                        "Speicher prüfen", CompanionAction.OPEN_STORAGE)));
        rules.add(rule("cache-cleanup", "Pflege", score(2, 2, 3, 3),
                s -> s.freeDiskMb != null && s.freeDiskMb < 20_000 && s.outputFolderMb != null && s.outputFolderMb > 2_000,
                new HintText(CompanionMood.THINKING, "Platz vor dem Download",
                        "Die Platte ist nicht mehr üppig und die Ausgabe ist schon groß. Erst aufräumen, dann neue Gewichte holen.",
                        "Speicher prüfen", CompanionAction.OPEN_STORAGE)));
    }

    private static Rule rule(String id, String category, int score, Predicate<SetupSnapshot> matches, HintText text) {
        return new Rule(id, category, score, matches, text);
    }

    private static boolean is(Boolean value) {
        return Boolean.TRUE.equals(value);
    }

    private static int vram(SetupSnapshot snapshot) {
        return snapshot.vramGb == null ? -1 : snapshot.vramGb;
    }
}
