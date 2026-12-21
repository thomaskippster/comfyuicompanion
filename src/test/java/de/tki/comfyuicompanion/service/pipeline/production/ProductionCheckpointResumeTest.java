package de.tki.comfyuicompanion.service.pipeline.production;

import de.tki.comfyuicompanion.domain.Scene;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductionCheckpointResumeTest {

    @TempDir
    Path tempDir;

    @Test
    void interruptedRunReusesFinishedClipsAndKeepsTheManifest() throws Exception {
        ExternalCommand commands = versionOnly();
        ProductionChoices choices = choices(true);
        ProductionSession first = ProductionSession.open(tempDir, choices, 2, false, "ffmpeg", true, true, commands);
        Scene done = new Scene("scene-a", "pad");
        Scene pending = new Scene("scene-b", "crowd");
        first.prepareScenes(List.of(done, pending));
        Path clip = tempDir.resolve("scene-a.mp4");
        Files.write(clip, new byte[2048]);
        first.recordClip(done, clip.toFile());
        first.markStage(ProductionStage.ASSETS, StageStatus.RUNNING, "interrupted");

        ProductionSession resumed = ProductionSession.open(tempDir, choices, 2, false, "ffmpeg", true, true, commands);
        assertTrue(resumed.resumed());
        assertTrue(resumed.consoleLines().get(0).contains("resumed"));
        assertEquals(StageStatus.PENDING, resumed.manifest().stage(ProductionStage.ASSETS).status());
        assertTrue(resumed.manifest().stage(ProductionStage.ASSETS).note().contains("interrupted"));
        assertEquals(2, resumed.manifest().decisions().size());

        Scene again = new Scene("scene-a", "pad");
        assertTrue(resumed.reuseClip(again));
        assertEquals(clip.toAbsolutePath().toString(), again.getVideoPath());
        Scene missing = new Scene("scene-b", "crowd");
        assertFalse(resumed.reuseClip(missing));
        assertTrue(Files.isRegularFile(resumedPath(first)));
    }

    @Test
    void turningResumeOffArchivesThePreviousManifest() throws Exception {
        ExternalCommand commands = versionOnly();
        ProductionSession first = ProductionSession.open(tempDir, choices(true), 1, false, "ffmpeg", true, true, commands);
        Scene scene = new Scene("scene-a", "pad");
        first.prepareScenes(List.of(scene));
        Path clip = tempDir.resolve("scene-a.mp4");
        Files.write(clip, new byte[2048]);
        first.recordClip(scene, clip.toFile());

        ProductionSession fresh = ProductionSession.open(tempDir, choices(false), 1, false, "ffmpeg", true, true, commands);
        assertFalse(fresh.resumed());
        assertFalse(fresh.reuseClip(new Scene("scene-a", "pad")));
        try (var files = Files.list(fresh.manifestDirectory())) {
            assertTrue(files.anyMatch(path -> path.getFileName().toString().startsWith("manifest-archived-")));
        }
    }

    @Test
    void referenceDurationChangesThePlanAndAFailedReviewRetriesOnce() throws Exception {
        Path reference = tempDir.resolve("reference.mp4");
        Files.write(reference, new byte[4096]);
        AtomicInteger stitches = new AtomicInteger();
        ExternalCommand commands = (command, timeout) -> {
            String joined = String.join(" ", command);
            if (joined.contains("-version")) {
                return ok("ffmpeg version 6");
            }
            if (joined.contains(reference.toAbsolutePath().toString()) && joined.contains("show_streams")) {
                return ok("{\"streams\":[{\"codec_type\":\"video\",\"codec_name\":\"h264\",\"width\":320,\"height\":180}],\"format\":{\"duration\":\"18.0\"}}");
            }
            if (joined.contains("show_streams")) {
                return ok("{\"streams\":[{\"codec_type\":\"video\",\"codec_name\":\"h264\",\"width\":1280,\"height\":720},{\"codec_type\":\"audio\",\"codec_name\":\"aac\"}],\"format\":{\"duration\":\"18.0\"}}");
            }
            if (joined.contains("volumedetect")) {
                return new ExternalCommand.CommandResult(0, new byte[0],
                        "mean_volume: -16.0 dB\nmax_volume: -5.0 dB".getBytes(StandardCharsets.UTF_8), false);
            }
            if (joined.contains("rawvideo")) {
                return new ExternalCommand.CommandResult(0, new byte[24], new byte[0], false);
            }
            return new ExternalCommand.CommandResult(1, new byte[0], new byte[0], false);
        };

        ProductionChoices choices = new ProductionChoices(
                "A rocket launch. People watch from the station.",
                ProductionPipelinePreset.CINEMATIC,
                false,
                reference.toString(),
                "FastWan 5B (Wan 2.2 - 16GB VRAM)",
                1280, 720, 16.0);
        ProductionSession session = ProductionSession.open(tempDir, choices, 3, false, "ffmpeg", true, true, commands);
        assertTrue(session.pacing().fromReference());
        assertEquals(18, session.pacing().totalSeconds(), 0.2);
        assertEquals(3, session.pacing().sceneSeconds().size());
        assertTrue(session.preflight().lines().stream().anyMatch(line -> line.contains("Reference clip is 18")));
        assertFalse(session.manifest().conceptLines().isEmpty());
        assertTrue(session.manifest().conceptLines().get(0).startsWith("1. Hook"));

        Scene scene = new Scene("scene-a", "launch");
        scene.setNarrationText("The rocket leaves the pad.");
        session.prepareScenes(List.of(scene));
        Path master = tempDir.resolve("master.mp4");
        Files.write(master, new byte[4096]);
        ProductionSession.PresentedMaster presented = session.presentMaster(master.toFile(), List.of(scene), () -> {
            stitches.incrementAndGet();
            return master.toFile();
        });

        assertEquals(1, stitches.get());
        assertEquals(RenderQualityGate.QualityLevel.FAIL, presented.report().verdict());
        assertTrue(presented.report().retryCompose());
        assertEquals(2, session.manifest().composeAttempts());
        assertTrue(Files.isRegularFile(session.manifestDirectory().resolve("subtitles.srt")));
        assertTrue(Files.readString(session.manifestDirectory().resolve("review.txt")).contains("BLACK"));
    }

    @Test
    void corruptManifestStartsAFreshRun() throws Exception {
        ProductionCheckpointStore store = new ProductionCheckpointStore(tempDir.resolve("video-architect").resolve("runs"));
        String runId = ProductionSession.runId("same idea", ProductionPipelinePreset.PRODUCT_TEASER, 720, 1280);
        Path manifest = store.manifestFile(runId);
        Files.createDirectories(manifest.getParent());
        Files.writeString(manifest, "{ this is not json");

        ProductionSession session = ProductionSession.open(tempDir, new ProductionChoices(
                "same idea", ProductionPipelinePreset.PRODUCT_TEASER, true, "", "FastWan 5B", 720, 1280, 16.0),
                2, false, "ffmpeg", false, false, versionOnly());
        assertFalse(session.resumed());
        assertEquals(runId, session.manifest().runId());
        assertEquals(ProductionPipelinePreset.PRODUCT_TEASER, session.manifest().preset());
    }

    private Path resumedPath(ProductionSession session) {
        return session.manifestDirectory().resolve("manifest.json");
    }

    private static ProductionChoices choices(boolean resume) {
        return new ProductionChoices(
                "A rocket launch from a desert pad.",
                ProductionPipelinePreset.CINEMATIC,
                resume,
                "",
                "FastWan 5B (Wan 2.2 - 16GB VRAM)",
                1280, 720, 16.0);
    }

    private static ExternalCommand versionOnly() {
        return (command, timeout) -> {
            if (String.join(" ", command).contains("-version")) {
                return ok("ffmpeg version");
            }
            return new ExternalCommand.CommandResult(1, new byte[0], new byte[0], false);
        };
    }

    private static ExternalCommand.CommandResult ok(String text) {
        return new ExternalCommand.CommandResult(0, text.getBytes(StandardCharsets.UTF_8), new byte[0], false);
    }
}
