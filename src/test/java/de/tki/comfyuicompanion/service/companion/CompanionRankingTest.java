package de.tki.comfyuicompanion.service.companion;

import de.tki.comfyuicompanion.service.pipeline.quality.VideoHardwareTier;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class CompanionRankingTest {

    @Test
    void catalogCoversTheRealApp() {
        List<CompanionRuleCatalog.Rule> rules = CompanionRuleCatalog.rules();
        assertTrue(rules.size() >= 50, "rules=" + rules.size());
        assertEquals(rules.stream().map(CompanionRuleCatalog.Rule::id).distinct().count(), rules.size());
        assertTrue(rules.stream().anyMatch(rule -> "Blocker".equals(rule.category())));
        assertTrue(rules.stream().anyMatch(rule -> "Hardware".equals(rule.category())));
        assertTrue(rules.stream().anyMatch(rule -> "Modelle".equals(rule.category())));
        assertTrue(rules.stream().anyMatch(rule -> "Nodes".equals(rule.category())));
        assertTrue(rules.stream().anyMatch(rule -> "Workflow".equals(rule.category())));
        assertTrue(rules.stream().anyMatch(rule -> "Einstellungen".equals(rule.category())));
        assertTrue(rules.stream().anyMatch(rule -> "Pflege".equals(rule.category())));
        assertTrue(rules.stream().anyMatch(rule -> "Einstieg".equals(rule.category())));
    }

    @Test
    void unreachableWaitsUntilALaunchHasFinished() {
        SetupSnapshot quiet = SetupSnapshot.builder()
                .comfyInstalled(true)
                .settingsConfigured(true)
                .comfyUrlExplicit(true)
                .comfyUrlLoopback(true)
                .comfyEndpoint("127.0.0.1:8188")
                .comfyReachable(false)
                .bridgeState(CompanionBridgeState.CURRENT)
                .gitAvailable(true)
                .huggingFaceTokenPresent(true)
                .build();
        assertTrue(new AnimeCompanionAdvisor().rank(quiet, null, new CompanionSnoozeStore(), 0).stream()
                .noneMatch(item -> "comfy-unreachable".equals(item.hint().id())));

        SetupSnapshot failedStart = SetupSnapshot.builder()
                .comfyInstalled(true)
                .settingsConfigured(true)
                .comfyUrlExplicit(true)
                .comfyUrlLoopback(true)
                .comfyEndpoint("127.0.0.1:8188")
                .comfyReachable(false)
                .comfyLaunchAttempted(true)
                .bridgeState(CompanionBridgeState.CURRENT)
                .gitAvailable(true)
                .huggingFaceTokenPresent(true)
                .build();
        assertEquals("comfy-unreachable", top(failedStart).hint().id());
        assertTrue(top(failedStart).hint().message().contains("wurde gestartet"));
    }

    @Test
    void idleSetupDoesNotLeadWithKeysOrNormalRam() {
        SetupSnapshot idle = SetupSnapshot.builder()
                .comfyInstalled(true)
                .settingsConfigured(true)
                .comfyUrlExplicit(true)
                .comfyUrlLoopback(true)
                .comfyEndpoint("127.0.0.1:8188")
                .comfyReachable(false)
                .bridgeState(CompanionBridgeState.CURRENT)
                .gitAvailable(true)
                .huggingFaceTokenPresent(false)
                .ramGb(16)
                .missingApiKeyProviders(List.of())
                .build();
        List<RankedHint> ranked = new AnimeCompanionAdvisor().rank(idle, null, new CompanionSnoozeStore(), 0);
        assertTrue(ranked.stream().noneMatch(item -> "huggingface-missing".equals(item.hint().id())));
        assertTrue(ranked.stream().noneMatch(item -> "hw-low-ram".equals(item.hint().id())));
        assertTrue(ranked.stream().noneMatch(item -> "api-keys-missing".equals(item.hint().id())));
    }

    @Test
    void freshInstallLeadsWithComfyUi() {
        assertEquals("comfy-missing", top(CompanionProfiles.freshInstall()).hint().id());
    }

    @Test
    void eightGigabyteGpuLeadsWithTheLowVramProfile() {
        RankedHint top = top(CompanionProfiles.gpu8());
        assertEquals("hw-8gb-profile", top.hint().id());
        assertEquals(CompanionAction.OPEN_VIDEO_TAB, top.hint().action());
    }

    @Test
    void sixteenGigabyteGpuLeadsWithFastWanProfile() {
        assertEquals("hw-16gb-profile", top(CompanionProfiles.gpu16()).hint().id());
    }

    @Test
    void cpuOnlyLeadsAwayFromVideoDiffusion() {
        assertEquals("hw-cpu-video", top(CompanionProfiles.cpuOnly()).hint().id());
    }

    @Test
    void fullyConfiguredLeadsWithASnapshot() {
        RankedHint top = top(CompanionProfiles.fullyConfigured());
        assertEquals("nodes-snapshot-before-update", top.hint().id());
        assertTrue(top.score() < top(CompanionProfiles.freshInstall()).score());
    }

    @Test
    void dismissalDownranksAndAcceptHides() {
        AnimeCompanionAdvisor advisor = new AnimeCompanionAdvisor();
        SetupSnapshot fresh = CompanionProfiles.freshInstall();
        CompanionLearning learning = new CompanionLearning();
        learning.dismiss("comfy-missing");
        learning.dismiss("comfy-missing");
        List<RankedHint> ranked = advisor.rank(fresh, learning, new CompanionSnoozeStore(), 0);
        assertNotEquals("comfy-missing", ranked.get(0).hint().id());
        assertTrue(ranked.stream().anyMatch(item -> "comfy-missing".equals(item.hint().id())));

        learning.accept("github-missing");
        ranked = advisor.rank(fresh, learning, new CompanionSnoozeStore(), 0);
        assertTrue(ranked.stream().noneMatch(item -> "github-missing".equals(item.hint().id())));
        learning.forgetSolved(java.util.Set.of());
        assertFalse(learning.isAccepted("github-missing"));
    }

    @Test
    void localWordingDoesNotChangeTheWinner() {
        List<RankedHint> ranked = new AnimeCompanionAdvisor().rank(CompanionProfiles.gpu8(), null, null, 0);
        CompanionLanguageModel model = new CompanionLanguageModel() {
            @Override
            public CompanionLlmBackend backend() {
                return CompanionLlmBackend.GEMMA;
            }

            @Override
            public Optional<String> complete(String systemPrompt, String userPrompt) {
                assertFalse(CompanionPromptSanitizer.containsSecret(userPrompt));
                return Optional.of("Nimm für diese Karte das Profil unter 12 GB.");
            }
        };
        List<RankedHint> phrased = new CompanionRecommendationEngine().phraseTop(ranked, model, true);
        assertEquals(ranked.get(0).hint().id(), phrased.get(0).hint().id());
        assertEquals(ranked.get(1).hint().id(), phrased.get(1).hint().id());
        assertTrue(phrased.get(0).hint().message().contains("unter 12 GB"));

        CompanionLanguageModel leak = new CompanionLanguageModel() {
            @Override
            public CompanionLlmBackend backend() {
                return CompanionLlmBackend.QWEN;
            }

            @Override
            public Optional<String> complete(String systemPrompt, String userPrompt) {
                return Optional.of("token=geheim");
            }
        };
        List<RankedHint> kept = new CompanionRecommendationEngine().phraseTop(ranked, leak, false);
        assertEquals(ranked.get(0).hint().message(), kept.get(0).hint().message());
    }

    private static RankedHint top(SetupSnapshot snapshot) {
        List<RankedHint> ranked = new AnimeCompanionAdvisor().rank(snapshot, null, new CompanionSnoozeStore(), 0);
        assertFalse(ranked.isEmpty());
        return ranked.get(0);
    }
}

final class CompanionProfiles {
    private CompanionProfiles() {
    }

    static SetupSnapshot freshInstall() {
        return SetupSnapshot.builder()
                .comfyInstalled(false)
                .settingsConfigured(false)
                .firstRun(true)
                .gitAvailable(false)
                .huggingFaceTokenPresent(false)
                .missingApiKeyProviders(List.of("Civitai"))
                .build();
    }

    static SetupSnapshot gpu8() {
        return readyBase()
                .videoArchitectEnabled(true)
                .vramGb(8)
                .cpuOnly(false)
                .selectedVideoTier(VideoHardwareTier.STANDARD_16GB)
                .fp8Weights(false)
                .bf16Weights(true)
                .refineStageEnabled(true)
                .build();
    }

    static SetupSnapshot gpu16() {
        return readyBase()
                .videoArchitectEnabled(true)
                .vramGb(16)
                .cpuOnly(false)
                .selectedVideoTier(VideoHardwareTier.LOW_VRAM)
                .build();
    }

    static SetupSnapshot cpuOnly() {
        return readyBase()
                .videoArchitectEnabled(true)
                .cpuOnly(true)
                .vramGb(0)
                .imageLabEnabled(true)
                .build();
    }

    static SetupSnapshot fullyConfigured() {
        return readyBase()
                .videoArchitectEnabled(true)
                .imageLabEnabled(true)
                .workflowHubEnabled(true)
                .vramGb(16)
                .ramGb(32)
                .cpuOnly(false)
                .selectedVideoTier(VideoHardwareTier.STANDARD_16GB)
                .tiledVaeEnabled(true)
                .clipOffloadEnabled(true)
                .fp8Weights(true)
                .bf16Weights(true)
                .hasVae(true)
                .hasTextEncoder(true)
                .hasUpscaler(true)
                .hasSdxl(true)
                .hasFlux(true)
                .extraPathsConfigured(true)
                .duplicateModelCount(0)
                .unusedLargeModelCount(0)
                .nodeSnapshotPresent(false)
                .recentPromptWeak(false)
                .negativePromptEmpty(false)
                .upscaleStageEnabled(true)
                .refineStageEnabled(true)
                .interpolateStageEnabled(true)
                .savedWorkflowsEmpty(false)
                .vaultPresent(true)
                .bridgeTokenPresent(true)
                .autoUpdateEnabled(true)
                .freeDiskMb(100_000L)
                .outputFolderMb(100L)
                .build();
    }

    private static SetupSnapshot.Builder readyBase() {
        return SetupSnapshot.builder()
                .comfyInstalled(true)
                .settingsConfigured(true)
                .comfyUrlExplicit(true)
                .comfyUrlLoopback(true)
                .comfyEndpoint("127.0.0.1:8188")
                .comfyReachable(true)
                .bridgeState(CompanionBridgeState.CURRENT)
                .gitAvailable(true)
                .huggingFaceTokenPresent(true)
                .nodeSnapshotPresent(true);
    }
}
