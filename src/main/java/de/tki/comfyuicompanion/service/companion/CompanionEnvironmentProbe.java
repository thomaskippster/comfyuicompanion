package de.tki.comfyuicompanion.service.companion;

import de.tki.comfyuicompanion.service.impl.ConfigService;
import de.tki.comfyuicompanion.service.impl.bridge.ProxyUrlValidator;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reads local files and, only for a loopback URL, one short HTTP status. No secrets are copied out.
 */
public final class CompanionEnvironmentProbe {

    static final List<String> VIDEO_MODEL_STEMS = List.of(
            "Wan2_2-TI2V-5B-FastWanFullAttn_bf16",
            "umt5_xxl_fp8_e4m3fn_scaled",
            "wan2.2_vae",
            "RealESRGAN_x2plus");

    private static final String[] MODEL_FOLDERS = {
            "", "checkpoints", "diffusion_models", "unet", "text_encoders", "clip", "vae", "upscale_models"
    };

    private final LoopbackHttpProbe httpProbe;

    public CompanionEnvironmentProbe() {
        this(new LoopbackHttpProbe());
    }

    public CompanionEnvironmentProbe(LoopbackHttpProbe httpProbe) {
        this.httpProbe = httpProbe == null ? new LoopbackHttpProbe(uri -> -1) : httpProbe;
    }

    public CompanionSnapshot inspect(ConfigService config, boolean gitAvailable) {
        return inspect(factsFrom(config, gitAvailable));
    }

    public CompanionSnapshot inspect(CompanionFacts facts) {
        CompanionFacts safe = facts == null
                ? new CompanionFacts(null, null, null, null, false, false, false, false, "", false, false)
                : facts;
        boolean comfyInstalled = hasMainPy(safe.comfyPath());
        boolean settingsConfigured = notBlank(safe.comfyPath()) && notBlank(safe.modelsPath());
        ParsedUrl url = parseUrl(safe.comfyUrl());
        boolean explicit = safe.comfyUrlExplicit();
        boolean reachable = false;
        if (explicit && url.loopback()) {
            int code = httpProbe.status(url.statusUri());
            reachable = code >= 200 && code < 300;
        }
        CompanionBridgeState bridge = comfyInstalled ? readBridge(safe.comfyPath()) : CompanionBridgeState.NOT_APPLICABLE;
        List<String> missingModels = List.of();
        List<String> missingNodes = List.of();
        if (safe.videoArchitectEnabled()) {
            missingModels = missingModels(safe.modelsPath(), safe.archivePath());
            missingNodes = missingNodes(safe.comfyPath());
        }
        List<String> missingKeys = new ArrayList<>();
        if (!safe.civitaiKeyPresent()) {
            missingKeys.add("Civitai");
        }
        String tts = safe.ttsProvider() == null ? "" : safe.ttsProvider().toLowerCase(Locale.ROOT);
        if (tts.contains("eleven") && !safe.elevenLabsKeyPresent()) {
            missingKeys.add("ElevenLabs");
        }
        return new CompanionSnapshot(
                comfyInstalled,
                settingsConfigured,
                explicit,
                url.loopback(),
                url.endpoint(),
                reachable,
                bridge,
                safe.videoArchitectEnabled(),
                missingModels,
                missingNodes,
                safe.gitAvailable(),
                safe.huggingFaceTokenPresent(),
                missingKeys);
    }

    public static CompanionFacts factsFrom(ConfigService config, boolean gitAvailable) {
        if (config == null) {
            return new CompanionFacts(null, null, null, null, false, false, false, false, "", false, gitAvailable);
        }
        String tts = config.getTtsProvider();
        return new CompanionFacts(
                config.getComfyUIPath(),
                config.getModelsPath(),
                config.getArchivePath(),
                config.getComfyUIUrl(),
                config.getComfyUIUrl() != null && !config.getComfyUIUrl().isBlank(),
                config.isVideoArchitectEnabled(),
                notBlank(config.getHfToken()),
                notBlank(config.getCivitaiApiKey()),
                tts,
                notBlank(config.getElevenLabsApiKey()),
                gitAvailable);
    }

    static CompanionBridgeState readBridge(String comfyPath) {
        if (!notBlank(comfyPath)) {
            return CompanionBridgeState.MISSING;
        }
        Path bridge = Path.of(comfyPath).resolve("custom_nodes").resolve("comfyuicompanion");
        if (!Files.isDirectory(bridge)) {
            return CompanionBridgeState.MISSING;
        }
        Path script = bridge.resolve("web").resolve("downloader.js");
        if (!sendsBearer(script)) {
            return CompanionBridgeState.OUTDATED;
        }
        return CompanionBridgeState.CURRENT;
    }

    private static boolean sendsBearer(Path script) {
        try {
            if (!Files.isRegularFile(script) || Files.size(script) > 262_144L) {
                return false;
            }
            String text = Files.readString(script, StandardCharsets.UTF_8);
            return text.contains("Authorization") && text.contains("Bearer");
        } catch (IOException ex) {
            return false;
        }
    }

    static List<String> missingModels(String modelsPath, String archivePath) {
        List<String> missing = new ArrayList<>();
        for (String stem : VIDEO_MODEL_STEMS) {
            if (!containsStem(modelsPath, stem) && !containsStem(archivePath, stem)) {
                missing.add(stem);
            }
        }
        return List.copyOf(missing);
    }

    static List<String> missingNodes(String comfyPath) {
        if (!notBlank(comfyPath)) {
            return List.of("Video Helper Suite", "Frame Interpolation");
        }
        Path nodes = Path.of(comfyPath).resolve("custom_nodes");
        List<String> missing = new ArrayList<>();
        if (!dirExists(nodes, "ComfyUI-Video-Helper-Suite") && !dirExists(nodes, "ComfyUI-VideoHelperSuite")) {
            missing.add("Video Helper Suite");
        }
        if (!dirExists(nodes, "ComfyUI-Frame-Interpolation")) {
            missing.add("Frame Interpolation");
        }
        return List.copyOf(missing);
    }

    private static boolean containsStem(String root, String stem) {
        if (!notBlank(root) || stem == null) {
            return false;
        }
        Path base = Path.of(root);
        String needle = stem.toLowerCase(Locale.ROOT);
        for (String folder : MODEL_FOLDERS) {
            Path dir = folder.isEmpty() ? base : base.resolve(folder);
            if (!Files.isDirectory(dir)) {
                continue;
            }
            try (var stream = Files.list(dir)) {
                if (stream.anyMatch(path -> {
                    Path name = path.getFileName();
                    return name != null && name.toString().toLowerCase(Locale.ROOT).contains(needle);
                })) {
                    return true;
                }
            } catch (IOException ignored) {
                // One unreadable folder should not fail the whole check.
            }
        }
        return false;
    }

    private static boolean dirExists(Path parent, String child) {
        return parent != null && Files.isDirectory(parent.resolve(child));
    }

    private static boolean hasMainPy(String comfyPath) {
        return notBlank(comfyPath) && Files.isRegularFile(Path.of(comfyPath).resolve("main.py"));
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private ParsedUrl parseUrl(String raw) {
        if (!notBlank(raw)) {
            return new ParsedUrl(false, "", null);
        }
        String trimmed = raw.trim();
        ProxyUrlValidator validator = new ProxyUrlValidator();
        if (!validator.isValidProxyUrl(trimmed)) {
            return new ParsedUrl(false, "", null);
        }
        try {
            URI uri = URI.create(trimmed);
            int port = uri.getPort() > 0 ? uri.getPort() : 80;
            String endpoint = uri.getHost() + ":" + port;
            URI status = URI.create(trimmed.replaceAll("/+$", "") + "/system_stats");
            return new ParsedUrl(true, endpoint, status);
        } catch (IllegalArgumentException ex) {
            return new ParsedUrl(false, "", null);
        }
    }

    private record ParsedUrl(boolean loopback, String endpoint, URI statusUri) {
    }
}
