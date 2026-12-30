package de.tki.comfyuicompanion.service.companion;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PixelSetupLogTest {

    @AfterEach
    void clearSink() {
        PixelSetupLog.setSink(null);
    }

    @Test
    void setupLinesReachTheDashboardSink() {
        List<String> lines = new ArrayList<>();
        PixelSetupLog.setSink(lines::add);
        PixelSetupLog.line("Whisper ist fertig eingerichtet und bereit.");
        assertEquals(1, lines.size());
        assertTrue(lines.get(0).startsWith("[Pixel] "));
        assertTrue(lines.get(0).contains("fertig eingerichtet"));
        assertTrue(lines.get(0).endsWith("\n"));
    }

    @Test
    void progressBarsAreThrottledAndCarriageReturnsBecomeLines() throws Exception {
        PixelProgressLines filter = new PixelProgressLines();
        assertEquals("Downloading 2%", filter.accept("Downloading 2%"));
        assertEquals(null, filter.accept("Downloading 4%"));
        assertEquals("Downloading 8%", filter.accept("Downloading 8%"));
        assertEquals("Downloading 100%", filter.accept("Downloading 100%"));

        List<String> lines = new ArrayList<>();
        String raw = "Collecting faster-whisper\rDownloading 10%\rDownloading 12%\rInstalling collected packages\n";
        PixelProgressLines.read(new ByteArrayInputStream(raw.getBytes(StandardCharsets.UTF_8)), lines::add);
        assertTrue(lines.contains("Collecting faster-whisper"));
        assertTrue(lines.contains("Downloading 10%"));
        assertFalse(lines.contains("Downloading 12%"));
        assertTrue(lines.contains("Installing collected packages"));
    }
}
