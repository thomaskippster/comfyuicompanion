package de.tki.comfyuicompanion.service.pipeline.production;

import de.tki.comfyuicompanion.domain.Scene;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * One checkpointed Video Architect run: preflight, scene reuse, and the final review.
 */
public final class ProductionSession {

    public static final String CLIP = "CLIP";
    public static final String NARRATION = "NARRATION";
    public static final String SFX = "SFX";
    public static final String MASTER = "MASTER";

    private final ProductionCheckpointStore store;
    private final ProductionManifest manifest;
    private final ProductionPreflight.PreflightPlan preflight;
    private final ReferencePacingGuide.PacingPlan pacing;
    private final String ffmpegPath;
    private final ExternalCommand commands;
    private final boolean resumed;
    private final List<String> consoleLines;

    private ProductionSession(ProductionCheckpointStore store, ProductionManifest manifest,
                              ProductionPreflight.PreflightPlan preflight, ReferencePacingGuide.PacingPlan pacing,
                              String ffmpegPath, ExternalCommand commands, boolean resumed, List<String> consoleLines) {
        this.store = store;
        this.manifest = manifest;
        this.preflight = preflight;
        this.pacing = pacing;
        this.ffmpegPath = ffmpegPath;
        this.commands = commands;
        this.resumed = resumed;
        this.consoleLines = consoleLines;
    }

    public static ProductionSession open(Path outputRoot, ProductionChoices choices, int sceneCount, boolean startImage,
                                         String ffmpegPath, boolean ttsAvailable, boolean comfyOnline,
                                         ExternalCommand commands) throws IOException {
        ProductionChoices active = choices == null
                ? new ProductionChoices("", ProductionPipelinePreset.CINEMATIC, true, "", "", 1280, 720, null)
                : choices;
        int count = sceneCount > 0 ? sceneCount : active.preset().suggestSceneCount(active.idea());
        String runId = runId(active.idea(), active.preset(), active.width(), active.height());
        Path root = outputRoot == null ? Path.of("output") : outputRoot;
        ProductionCheckpointStore store = new ProductionCheckpointStore(root.resolve("video-architect").resolve("runs"));
        String resolvedFfmpeg = ffmpegPath == null || ffmpegPath.isBlank() ? "ffmpeg" : ffmpegPath;
        ExternalCommand runner = commands == null ? new ProcessExternalCommand() : commands;

        boolean resumeRequested = active.resume();
        ProductionManifest existing = resumeRequested ? store.load(runId).orElse(null) : null;
        boolean resumed = existing != null;
        if (!resumeRequested) {
            store.archive(runId);
        }
        ProductionManifest manifest = existing != null
                ? existing
                : new ProductionManifest(runId, active.idea(), active.preset(), active.width(), active.height(), System.currentTimeMillis());
        if (resumed) {
            manifest.reopenUnfinished();
        }
        manifest.setReferencePath(active.referenceClip());

        Double referenceDuration = readReferenceDuration(active.referenceClip(), resolvedFfmpeg, runner);
        String referenceNote;
        if (active.referenceClip() == null || active.referenceClip().isBlank()) {
            referenceNote = "No reference clip. Pacing comes from the preset.";
        } else if (referenceDuration == null) {
            referenceNote = "The reference clip could not be read. Pacing falls back to the preset.";
        } else {
            referenceNote = String.format(Locale.US, "Reference clip is %.0f s. Scene lengths follow it; the subject stays the current idea.", referenceDuration);
        }
        ReferencePacingGuide.PacingPlan pacing = ReferencePacingGuide.guide(active.preset(), count, referenceDuration);
        ModelRoutingAdvisor.RoutingDecision routing = ModelRoutingAdvisor.route(
                active.preset(), active.requestedModel(), active.vramGib(), startImage);
        ProductionEnvironment.ToolCheck ffmpegCheck = ProductionEnvironment.check(resolvedFfmpeg, runner);
        ProductionEnvironment.ToolCheck ffprobeCheck = ProductionEnvironment.check(
                ProductionEnvironment.ffprobePath(resolvedFfmpeg), runner);
        ProductionPreflight.PreflightPlan preflight = ProductionPreflight.plan(
                active.preset(), count, pacing.totalSeconds(), active.width(), active.height(), routing,
                ffmpegCheck == ProductionEnvironment.ToolCheck.READY,
                ffmpegCheck == ProductionEnvironment.ToolCheck.MISSING,
                ffprobeCheck == ProductionEnvironment.ToolCheck.READY,
                ttsAvailable, comfyOnline, referenceNote);
        if (!resumed) {
            manifest.addDecision("ROUTING", routing.displayName(), routing.reason(), routing.fallbackDisplayName());
            manifest.addDecision("PACING", active.preset().name(), pacing.note(), referenceNote);
            manifest.replaceConceptLines(ConceptOutline.outline(active.idea(), active.preset(), pacing));
        } else if (manifest.conceptLines().isEmpty()) {
            manifest.replaceConceptLines(ConceptOutline.outline(active.idea(), active.preset(), pacing));
        }
        manifest.markStage(ProductionStage.PLAN, StageStatus.COMPLETED, preflight.oneLine());
        store.save(manifest);

        List<String> lines = new ArrayList<>();
        lines.add("Production " + runId + (resumed ? " resumed at " + manifest.nextStage() : " started") + ".");
        lines.add(preflight.oneLine());
        lines.add(routing.reason());
        lines.add(pacing.note());
        if (!resumed) {
            int preview = Math.min(4, manifest.conceptLines().size());
            for (int i = 0; i < preview; i++) {
                lines.add(manifest.conceptLines().get(i));
            }
        }
        for (String blocker : preflight.blockers()) {
            lines.add("Blocked: " + blocker);
        }
        for (String warning : preflight.warnings()) {
            if (!warning.equals(routing.reason())) {
                lines.add("Note: " + warning);
            }
        }
        lines.add("Manifest: " + store.manifestFile(runId));
        return new ProductionSession(store, manifest, preflight, pacing, resolvedFfmpeg, runner, resumed, List.copyOf(lines));
    }

    public ProductionManifest manifest() {
        return manifest;
    }

    public Path manifestDirectory() {
        return store.runDirectory(manifest.runId());
    }

    public ProductionPreflight.PreflightPlan preflight() {
        return preflight;
    }

    public ReferencePacingGuide.PacingPlan pacing() {
        return pacing;
    }

    public boolean resumed() {
        return resumed;
    }

    public List<String> consoleLines() {
        return consoleLines;
    }

    public void prepareScenes(List<Scene> scenes) throws IOException {
        boolean kept = false;
        if (scenes != null) {
            for (Scene scene : scenes) {
                if (reuseClip(scene)) {
                    kept = true;
                }
            }
            if (!kept) {
                manifest.preset().applyTiming(scenes, pacing.sceneSeconds());
            }
            for (Scene scene : scenes) {
                if (scene == null || scene.getSceneId() == null) {
                    continue;
                }
                if (findReusable(scene.getSceneId()) == null) {
                    manifest.upsertAsset(new ProductionManifest.AssetRecord(
                            scene.getSceneId(), CLIP, "", 0, StageStatus.PENDING));
                }
            }
        }
        manifest.markStage(ProductionStage.SCRIPT, StageStatus.COMPLETED,
                (scenes == null ? 0 : scenes.size()) + " scenes");
        store.save(manifest);
    }

    public boolean reuseClip(Scene scene) {
        if (scene == null || scene.getSceneId() == null) {
            return false;
        }
        ProductionManifest.AssetRecord asset = findReusable(scene.getSceneId());
        if (asset == null) {
            return false;
        }
        scene.setVideoPath(asset.path());
        return true;
    }

    public void recordClip(Scene scene, File file) throws IOException {
        if (scene == null) {
            return;
        }
        recordAsset(scene.getSceneId(), CLIP, file);
        if (file != null) {
            scene.setVideoPath(file.getAbsolutePath());
        }
    }

    public void recordAsset(String sceneId, String kind, File file) throws IOException {
        if (sceneId == null || sceneId.isBlank() || file == null || !file.isFile() || file.length() < 32) {
            return;
        }
        manifest.upsertAsset(new ProductionManifest.AssetRecord(
                sceneId, kind == null ? CLIP : kind, file.getAbsolutePath(), file.length(), StageStatus.COMPLETED));
        store.save(manifest);
    }

    public void markStage(ProductionStage stage, StageStatus status, String note) {
        try {
            manifest.markStage(stage, status, note);
            store.save(manifest);
        } catch (IOException ex) {
            // The render continues. The next successful checkpoint overwrites this miss.
        }
    }

    public boolean shouldRetryCompose(RenderQualityGate.QualityReport report) {
        return report != null && report.retryCompose() && manifest.composeAttempts() < 2;
    }

    /**
     * Reviews the master and, when the gate asks for it, stitches one more time.
     */
    public PresentedMaster presentMaster(File master, List<Scene> scenes, java.util.function.Supplier<File> restitch) throws IOException {
        RenderQualityGate.QualityReport report = reviewMaster(master, scenes);
        File current = master;
        if (shouldRetryCompose(report) && restitch != null) {
            File again = restitch.get();
            if (again != null) {
                current = again;
                report = reviewMaster(again, scenes);
            }
        }
        return new PresentedMaster(current, report);
    }

    public RenderQualityGate.QualityReport reviewMaster(File master, List<Scene> scenes) throws IOException {
        manifest.setComposeAttempts(manifest.composeAttempts() + 1);
        String srt = SubtitleCueSheet.write(scenes);
        try {
            store.writeSibling(manifest.runId(), "subtitles.srt", srt);
        } catch (IOException ex) {
            srt = "";
        }
        FfprobeMediaProbe probe = new FfprobeMediaProbe(ffmpegPath, commands);
        MediaInspection media = master == null || !master.isFile()
                ? MediaInspection.missing(master == null ? "master" : master.getAbsolutePath())
                : probe.inspect(master.toPath());
        List<FrameSample> frames = List.of();
        if (master != null && media.available() && media.durationSeconds() != null && media.durationSeconds() > 0) {
            frames = new FfmpegFrameSampler(ffmpegPath, commands).sample(master.toPath(), media.durationSeconds());
        }
        List<String> narration = new ArrayList<>();
        List<Double> durations = new ArrayList<>();
        if (scenes != null) {
            for (Scene scene : scenes) {
                narration.add(scene.getNarrationText());
                durations.add(SubtitleCueSheet.sceneSeconds(scene));
            }
        }
        RenderQualityGate.QualityReport report = RenderQualityGate.review(new RenderQualityGate.QualityInput(
                manifest.preset(), media, frames, narration, srt, pacing.totalSeconds(),
                scenes == null ? 0 : scenes.size(), durations));
        manifest.setReview(report.verdict().name(), report.summary());
        if (master != null && master.isFile()) {
            manifest.upsertAsset(new ProductionManifest.AssetRecord(
                    "master", MASTER, master.getAbsolutePath(), master.length(),
                    report.verdict() == RenderQualityGate.QualityLevel.FAIL ? StageStatus.FAILED : StageStatus.COMPLETED));
        }
        manifest.markStage(ProductionStage.COMPOSE, StageStatus.COMPLETED,
                master == null ? "" : master.getAbsolutePath());
        manifest.markStage(ProductionStage.REVIEW,
                report.verdict() == RenderQualityGate.QualityLevel.FAIL ? StageStatus.FAILED : StageStatus.COMPLETED,
                report.summary());
        store.save(manifest);
        store.writeSibling(manifest.runId(), "review.txt", String.join("\n", report.consoleLines()));
        return report;
    }

    private ProductionManifest.AssetRecord findReusable(String sceneId) {
        ProductionManifest.AssetRecord asset = manifest.findAsset(sceneId, CLIP);
        if (asset == null || asset.status() != StageStatus.COMPLETED || asset.path() == null || asset.path().isBlank()) {
            return null;
        }
        File file = new File(asset.path());
        if (!file.isFile() || file.length() <= 1024) {
            return null;
        }
        return asset;
    }

    private static Double readReferenceDuration(String referenceClip, String ffmpegPath, ExternalCommand commands) {
        if (referenceClip == null || referenceClip.isBlank()) {
            return null;
        }
        File file = new File(referenceClip);
        if (!file.isFile()) {
            return null;
        }
        MediaInspection inspection = new FfprobeMediaProbe(ffmpegPath, commands).inspect(file.toPath());
        if (!inspection.available()) {
            return null;
        }
        return inspection.durationSeconds();
    }

    public static String runId(String idea, ProductionPipelinePreset preset, int width, int height) {
        String material = (preset == null ? ProductionPipelinePreset.CINEMATIC : preset).name()
                + "|" + width + "x" + height + "|" + normalize(idea);
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(material.getBytes(StandardCharsets.UTF_8));
            return "va-" + HexFormat.of().formatHex(hash, 0, 6);
        } catch (NoSuchAlgorithmException ex) {
            return "va-" + Integer.toHexString(material.hashCode());
        }
    }

    private static String normalize(String idea) {
        if (idea == null) {
            return "";
        }
        return idea.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    /**
     * @param file master file after the optional compose retry
     * @param report quality gate result for that file
     */
    public record PresentedMaster(File file, RenderQualityGate.QualityReport report) {
    }
}
