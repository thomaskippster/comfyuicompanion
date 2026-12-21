package de.tki.comfyuicompanion.service.pipeline.production;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RenderQualityGateTest {

    @Test
    void healthyMasterPasses() {
        RenderQualityGate.QualityReport report = RenderQualityGate.review(input(
                healthyMedia(5.0, -18.0, -6.0),
                List.of(bright(1), bright(2), bright(3), bright(4)),
                "The rocket leaves the pad.",
                srt("The rocket leaves the pad.", 5),
                5.0,
                List.of(5.0)));

        assertEquals(RenderQualityGate.QualityLevel.PASS, report.verdict());
        assertFalse(report.retryCompose());
        assertTrue(report.summary().contains("PASS"));
    }

    @Test
    void missingFileFailsAndAsksForAnotherCompose() {
        RenderQualityGate.QualityReport report = RenderQualityGate.review(input(
                MediaInspection.missing("master.mp4"),
                List.of(),
                "",
                "",
                5,
                List.of(5.0)));

        assertEquals(RenderQualityGate.QualityLevel.FAIL, report.verdict());
        assertTrue(report.retryCompose());
        assertTrue(report.consoleLines().stream().anyMatch(line -> line.contains("FILE")));
    }

    @Test
    void blackFramesFailAndAFreezeOnlyWarns() {
        byte[] black = new byte[32];
        RenderQualityGate.QualityReport dark = RenderQualityGate.review(input(
                healthyMedia(5, -18, -6),
                List.of(FrameSample.fromGray(0.2, black), FrameSample.fromGray(1, black),
                        FrameSample.fromGray(2, black), FrameSample.fromGray(3, black)),
                "Launch",
                srt("Launch", 5),
                5,
                List.of(5.0)));
        assertEquals(RenderQualityGate.QualityLevel.FAIL, dark.verdict());
        assertTrue(dark.retryCompose());

        byte[] held = new byte[32];
        java.util.Arrays.fill(held, (byte) 140);
        RenderQualityGate.QualityReport frozen = RenderQualityGate.review(input(
                healthyMedia(5, -18, -6),
                List.of(FrameSample.fromGray(0.2, held), FrameSample.fromGray(1, held),
                        FrameSample.fromGray(2, held), FrameSample.fromGray(3, held)),
                "Launch",
                srt("Launch", 5),
                5,
                List.of(5.0)));
        assertEquals(RenderQualityGate.QualityLevel.WARN, frozen.verdict());
        assertTrue(frozen.summary().contains("FREEZE") || frozen.summary().contains("identical"));
        assertFalse(frozen.retryCompose());
    }

    @Test
    void silenceClippingAndSubtitleMisalignmentWarn() {
        MediaInspection loud = healthyMedia(5, -55, -0.2);
        RenderQualityGate.QualityReport report = RenderQualityGate.review(input(
                loud,
                List.of(bright(1), bright(2), bright(3), bright(9)),
                "The rocket leaves the pad.",
                srt("Completely different words", 5),
                5,
                List.of(12.0)));

        assertEquals(RenderQualityGate.QualityLevel.WARN, report.verdict());
        String summary = report.summary();
        assertTrue(summary.contains("silent") || summary.contains("SILENCE"));
        assertTrue(summary.contains("clipping") || summary.contains("CLIPPING"));
        assertTrue(summary.contains("narration") || summary.contains("SUBTITLE"));
        assertTrue(summary.contains("Scene lengths") || summary.contains("ALIGNMENT"));
    }

    @Test
    void unavailableProbeDoesNotFailARealFile() {
        MediaInspection inspection = MediaInspection.unavailable("ffprobe is not installed.", true, 50_000);
        RenderQualityGate.QualityReport report = RenderQualityGate.review(input(
                inspection, List.of(), "", "", 5, List.of()));

        assertEquals(RenderQualityGate.QualityLevel.WARN, report.verdict());
        assertFalse(report.retryCompose());
        assertTrue(report.summary().contains("ffprobe"));
    }

    @Test
    void ffprobeJsonBannerAndLoudnessAreParsed() {
        String json = """
                {"streams":[
                  {"codec_type":"video","codec_name":"h264","width":1280,"height":720},
                  {"codec_type":"audio","codec_name":"aac"}
                ],"format":{"duration":"5.500"}}
                """;
        MediaInspection parsed = FfprobeMediaProbe.parseJson(json, 4096);
        assertTrue(parsed.hasVideo());
        assertTrue(parsed.hasAudio());
        assertEquals("h264", parsed.videoCodec());
        assertEquals(5.5, parsed.durationSeconds(), 0.01);
        assertEquals(1280, parsed.width());

        MediaInspection banner = FfprobeMediaProbe.parseBanner(
                "Duration: 00:00:04.25, start: 0.000000\nStream #0:0: Video: hevc, 1920x1080\nStream #0:1: Audio: aac\n",
                1000);
        assertEquals("hevc", banner.videoCodec());
        assertEquals(4.25, banner.durationSeconds(), 0.01);
        assertEquals(1920, banner.width());
    }

    @Test
    void frameSamplerReadsGrayFramesFromTheCommandRunner() throws Exception {
        FfmpegFrameSampler sampler = new FfmpegFrameSampler("ffmpeg", (command, timeout) -> {
            byte[] gray = new byte[16];
            java.util.Arrays.fill(gray, (byte) 200);
            return new ExternalCommand.CommandResult(0, gray, new byte[0], false);
        });
        java.nio.file.Path media = java.nio.file.Files.createTempFile("frame", ".mp4");
        java.nio.file.Files.writeString(media, "not-a-real-video");
        List<FrameSample> samples = sampler.sample(media, 10);
        assertEquals(4, samples.size());
        assertEquals(200, samples.get(0).meanLuminance(), 0.1);
        java.nio.file.Files.deleteIfExists(media);
    }

    private static RenderQualityGate.QualityInput input(MediaInspection media, List<FrameSample> frames,
                                                        String narration, String srt, double planned,
                                                        List<Double> sceneDurations) {
        return new RenderQualityGate.QualityInput(
                ProductionPipelinePreset.CINEMATIC,
                media,
                frames,
                List.of(narration),
                srt,
                planned,
                1,
                sceneDurations);
    }

    private static MediaInspection healthyMedia(double duration, double mean, double max) {
        return new MediaInspection(true, "", true, 20_000, true, true, "h264", "aac",
                duration, mean, max, 1280, 720);
    }

    private static FrameSample bright(int salt) {
        byte[] gray = new byte[48];
        java.util.Arrays.fill(gray, (byte) 180);
        gray[0] = (byte) (salt * 40);
        return FrameSample.fromGray(salt, gray);
    }

    private static String srt(String text, double seconds) {
        return "1\n00:00:00,000 --> 00:00:0" + (int) seconds + ",000\n" + text + "\n";
    }

    @Test
    void cueSheetRoundTripsNarration() {
        de.tki.comfyuicompanion.domain.Scene scene = new de.tki.comfyuicompanion.domain.Scene("s1", "visual");
        scene.setStartFrame(0);
        scene.setEndFrame(90);
        scene.setNarrationText("Count the stages.");
        String srt = SubtitleCueSheet.write(List.of(scene));
        List<SubtitleCueSheet.Cue> cues = SubtitleCueSheet.parse(srt);
        assertEquals(1, cues.size());
        assertEquals("Count the stages.", cues.get(0).text());
        assertEquals(3.0, cues.get(0).endSeconds(), 0.05);
        assertTrue(srt.getBytes(StandardCharsets.UTF_8).length > 0);
    }
}
