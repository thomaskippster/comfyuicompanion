package de.tki.comfyuicompanion.service.companion;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class AnimeCompanionAdvisorTest {

    @Test
    void reportsEachSetupGapOnceAndInGerman() {
        CompanionSnapshot snapshot = new CompanionSnapshot(
                false, false, false, false, "", false,
                CompanionBridgeState.NOT_APPLICABLE, true,
                List.of("Wan2_2-TI2V-5B-FastWanFullAttn_bf16"),
                List.of("Video Helper Suite"),
                false, false, List.of("Civitai", "ElevenLabs"));
        List<CompanionHint> hints = new AnimeCompanionAdvisor().evaluate(snapshot, new CompanionSnoozeStore(), 0);

        assertEquals(hints.stream().map(CompanionHint::id).distinct().count(), hints.size());
        assertHint(hints, "comfy-missing", CompanionAction.OPEN_SETTINGS, "ComfyUI");
        assertHint(hints, "video-models-missing", CompanionAction.OPEN_DOWNLOADS, "Wan2_2");
        assertHint(hints, "video-nodes-missing", CompanionAction.OPEN_VIDEO_SETUP, "Video Helper Suite");
        assertHint(hints, "settings-unconfigured", CompanionAction.OPEN_PATHS, "Modellordner");
        assertHint(hints, "github-missing", CompanionAction.OPEN_SETTINGS, "GitHub");
        assertHint(hints, "huggingface-missing", CompanionAction.OPEN_API_KEYS, "Hugging");
        assertHint(hints, "api-keys-missing", CompanionAction.OPEN_API_KEYS, "ElevenLabs");
        assertTrue(hints.stream().noneMatch(hint -> "comfy-unreachable".equals(hint.id())));
    }

    @Test
    void snoozeHidesAHintUntilItExpires() {
        CompanionSnapshot snapshot = CompanionSnapshot.ready();
        SetupSnapshot missing = SetupSnapshot.builder()
                .comfyInstalled(true)
                .settingsConfigured(true)
                .comfyUrlExplicit(true)
                .comfyUrlLoopback(true)
                .comfyEndpoint("127.0.0.1:8188")
                .comfyReachable(false)
                .comfyLaunchAttempted(true)
                .bridgeState(CompanionBridgeState.OUTDATED)
                .gitAvailable(true)
                .huggingFaceTokenPresent(true)
                .build();
        CompanionSnoozeStore snooze = new CompanionSnoozeStore();
        AnimeCompanionAdvisor advisor = new AnimeCompanionAdvisor();
        snooze.snooze("bridge-outdated", 5_000);
        snooze.snooze("comfy-unreachable", 5_000);

        assertTrue(advisor.rank(missing, null, snooze, 1_000).isEmpty());
        List<CompanionHint> later = advisor.rank(missing, null, snooze, 5_000).stream().map(RankedHint::hint).toList();
        assertHint(later, "comfy-unreachable", CompanionAction.SCAN_COMFY, "127.0.0.1:8188");
        assertHint(later, "bridge-outdated", CompanionAction.INSTALL_BRIDGE, "401");
        assertTrue(advisor.evaluate(snapshot, snooze, 1_000).isEmpty());
    }

    @Test
    void refusesNonLoopbackAndDetectsBridgeModelsAndKeys(@TempDir Path root) throws Exception {
        Path comfy = root.resolve("ComfyUI");
        Files.createDirectories(comfy.resolve("custom_nodes/comfyuicompanion/web"));
        Files.writeString(comfy.resolve("main.py"), "print('comfy')");
        Files.writeString(comfy.resolve("custom_nodes/comfyuicompanion/web/downloader.js"),
                "headers['Authorization'] = `Bearer ${apiToken}`;");
        Path models = root.resolve("models");
        Files.createDirectories(models.resolve("upscale_models"));
        Files.writeString(models.resolve("upscale_models/RealESRGAN_x2plus.pth"), "x");
        Files.createDirectories(models.resolve("vae"));
        Files.writeString(models.resolve("vae/wan2.2_vae.safetensors"), "x");

        AtomicInteger calls = new AtomicInteger();
        LoopbackHttpProbe http = new LoopbackHttpProbe(uri -> {
            calls.incrementAndGet();
            return 200;
        });
        CompanionEnvironmentProbe probe = new CompanionEnvironmentProbe(http);

        CompanionSnapshot external = probe.inspect(facts(comfy, models, "http://example.com:8188", true, "ComfyUI KokoroTTS", false));
        assertEquals(0, calls.get());
        assertFalse(external.comfyUrlLoopback());
        assertFalse(external.comfyReachable());

        CompanionSnapshot local = probe.inspect(facts(comfy, models, "http://127.0.0.1:8188", true, "ComfyUI ElevenLabs", false));
        assertEquals(1, calls.get());
        assertTrue(local.comfyInstalled());
        assertTrue(local.comfyReachable());
        assertEquals(CompanionBridgeState.CURRENT, local.bridgeState());
        assertEquals(List.of("Wan2_2-TI2V-5B-FastWanFullAttn_bf16", "umt5_xxl_fp8_e4m3fn_scaled"), local.missingVideoModels());
        assertTrue(local.missingCustomNodes().contains("Frame Interpolation"));
        assertEquals(List.of("Civitai", "ElevenLabs"), local.missingApiKeyProviders());

        Files.writeString(comfy.resolve("custom_nodes/comfyuicompanion/web/downloader.js"), "fetch('/old')");
        CompanionSnapshot outdated = probe.inspect(facts(comfy, models, "http://127.0.0.1:8188", false, "ComfyUI Qwen-TTS", true));
        assertEquals(CompanionBridgeState.OUTDATED, outdated.bridgeState());
        assertEquals(List.of("Civitai"), outdated.missingApiKeyProviders());
        assertTrue(outdated.missingVideoModels().isEmpty());
    }

    @Test
    void loopbackProbeNeverCallsTheNetworkForOtherHosts() {
        AtomicInteger calls = new AtomicInteger();
        LoopbackHttpProbe probe = new LoopbackHttpProbe(uri -> {
            calls.incrementAndGet();
            return 200;
        });
        assertEquals(-1, probe.status(URI.create("http://example.com/system_stats")));
        assertEquals(-1, probe.status(URI.create("http://localhost:8188/system_stats")));
        assertEquals(200, probe.status(URI.create("http://127.0.0.1:8188/system_stats")));
        assertEquals(1, calls.get());
    }

    @Test
    void prefersQwenWhenConfiguredThenGemmaThenRules() {
        assertEquals(CompanionLlmBackend.QWEN, CompanionLlmSelection.choose("qwen-2.5-7b", id -> true).backend());
        assertEquals(CompanionLlmBackend.GEMMA,
                CompanionLlmSelection.choose("qwen-2.5-7b", "gemma-3-4b"::equals).backend());
        assertEquals(CompanionLlmBackend.GEMMA,
                CompanionLlmSelection.choose("gemma-3-4b", "gemma-3-4b"::equals).backend());
        assertEquals(CompanionLlmBackend.RULES, CompanionLlmSelection.choose("gemma-3-4b", id -> false).backend());
    }

    @Test
    void suggestionUsesLocalTextAndDropsSecrets() {
        CompanionSnapshot ready = CompanionSnapshot.ready();
        CompanionLanguageModel gemma = new CompanionLanguageModel() {
            @Override
            public CompanionLlmBackend backend() {
                return CompanionLlmBackend.GEMMA;
            }

            @Override
            public Optional<String> complete(String systemPrompt, String userPrompt) {
                assertFalse(userPrompt.contains("hf_"));
                assertFalse(userPrompt.contains("sk-"));
                assertTrue(systemPrompt.contains("Deutsch"));
                return Optional.of("Halte den negativen Prompt kurz und nenne eine Kamerabewegung.");
            }
        };
        CompanionHint hint = new AnimeCompanionImprover().suggest(ready, gemma);
        assertEquals("improve-llm", hint.id());
        assertTrue(hint.message().contains("Kamerabewegung"));

        CompanionLanguageModel leaky = new CompanionLanguageModel() {
            @Override
            public CompanionLlmBackend backend() {
                return CompanionLlmBackend.QWEN;
            }

            @Override
            public Optional<String> complete(String systemPrompt, String userPrompt) {
                return Optional.of("Nutze token=supersecret bitte");
            }
        };
        CompanionHint fallback = new AnimeCompanionImprover().suggest(ready, leaky);
        assertEquals("improve-rules", fallback.id());
        assertFalse(fallback.message().contains("supersecret"));
    }

    @Test
    void statePromptOmitsSecretLikeNames() {
        CompanionSnapshot snapshot = new CompanionSnapshot(
                true, true, true, true, "127.0.0.1:8188", true,
                CompanionBridgeState.CURRENT, true,
                List.of("umt5_xxl_fp8_e4m3fn_scaled", "hf_abcdefghijklmnop"),
                List.of(), true, false, List.of());
        String prompt = CompanionPromptSanitizer.statePrompt(snapshot);
        assertTrue(prompt.contains("umt5_xxl_fp8_e4m3fn_scaled"));
        assertFalse(prompt.contains("hf_"));
        assertFalse(CompanionPromptSanitizer.containsSecret(prompt));
    }

    @Test
    void routerOpensTheMatchingScreen() {
        List<String> opened = new ArrayList<>();
        CompanionActionRouter.Targets targets = new CompanionActionRouter.Targets() {
            @Override public void openSettings() { opened.add("settings"); }
            @Override public void openPaths() { opened.add("paths"); }
            @Override public void scanComfy() { opened.add("scan"); }
            @Override public void installBridge() { opened.add("bridge"); }
            @Override public void openApiKeys() { opened.add("keys"); }
            @Override public void openVideoSetup() { opened.add("video"); }
            @Override public void openDownloads() { opened.add("downloads"); }
        };
        CompanionActionRouter router = new CompanionActionRouter();
        router.run(CompanionAction.OPEN_SETTINGS, targets);
        router.run(CompanionAction.OPEN_PATHS, targets);
        router.run(CompanionAction.SCAN_COMFY, targets);
        router.run(CompanionAction.INSTALL_BRIDGE, targets);
        router.run(CompanionAction.OPEN_API_KEYS, targets);
        router.run(CompanionAction.OPEN_VIDEO_SETUP, targets);
        router.run(CompanionAction.OPEN_DOWNLOADS, targets);
        router.run(CompanionAction.NONE, targets);
        assertEquals(List.of("settings", "paths", "scan", "bridge", "keys", "video", "downloads"), opened);
    }

    private static void assertHint(List<CompanionHint> hints, String id, CompanionAction action, String messagePart) {
        CompanionHint hint = hints.stream().filter(item -> id.equals(item.id())).findFirst().orElse(null);
        assertNotNull(hint, id);
        assertEquals(action, hint.action());
        assertTrue(hint.message().contains(messagePart), hint.message());
        assertFalse(hint.message().isBlank());
    }

    private static CompanionFacts facts(Path comfy, Path models, String url, boolean video, String tts, boolean elevenKey) {
        return new CompanionFacts(
                comfy.toString(), models.toString(), null, url, true, video,
                false, false, tts, elevenKey, true);
    }
}
