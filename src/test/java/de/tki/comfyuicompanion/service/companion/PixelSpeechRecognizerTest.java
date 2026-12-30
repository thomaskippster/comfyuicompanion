package de.tki.comfyuicompanion.service.companion;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PixelSpeechRecognizerTest {

    @Test
    void germanAppleTreeRequestIsAnImageGenerationTurn() {
        PixelTurn turn = new PixelConversation().turn(
                "Erzeuge das Bild von einem Baum mit grünen Äpfeln", List.of(), null, false, null);
        assertEquals(CompanionAction.GENERATE_IMAGE, turn.action());
        assertTrue(turn.detail().toLowerCase().contains("baum"));
        assertTrue(PixelOrders.subject("Erzeuge das Bild von einem Baum mit grünen Äpfeln")
                .toLowerCase().contains("grünen"));
    }

    @Test
    void skippedHarnessDoesNotStartWhisper() {
        PixelSpeechRecognizer recognizer = new PixelSpeechRecognizer();
        PixelListenResult result = recognizer.transcribe(Path.of("missing-pixel-sample.wav"));
        assertFalse(result.ok());
        recognizer.close();
    }

    @Test
    @EnabledIf("germanSampleAndWhisperAreAvailable")
    void recognizesTheGermanAppleTreeSample() throws Exception {
        Path wav = Path.of("src/test/resources/companion/german-apple-tree.wav");
        System.setProperty("pixel.stt.language", "de");
        PixelWhisperConsent.remember(PixelWhisperConsent.Choice.ACCEPTED);
        try (PixelSpeechRecognizer recognizer = new PixelSpeechRecognizer(true)) {
            recognizer.setAllowDownload(true);
            PixelListenResult result = recognizer.transcribe(wav);
            assertTrue(result.ok(), result.userMessage());
            String heard = result.text().toLowerCase();
            assertTrue(heard.contains("bild"), result.text());
            assertTrue(heard.contains("baum"), result.text());
            assertTrue(heard.contains("äpfel") || heard.contains("apfel"), result.text());
            PixelTurn turn = new PixelConversation().turn(result.text(), List.of(), null, false, null);
            assertEquals(CompanionAction.GENERATE_IMAGE, turn.action());
            assertTrue(turn.detail().toLowerCase().contains("baum"));
        } finally {
            System.clearProperty("pixel.stt.language");
        }
    }

    static boolean germanSampleAndWhisperAreAvailable() {
        if (!Boolean.getBoolean("comfyuicompanion.pixelSttLive")) {
            return false;
        }
        Path wav = Path.of("src/test/resources/companion/german-apple-tree.wav");
        if (!wav.toFile().isFile()) {
            return false;
        }
        try {
            Process process = new ProcessBuilder("python3", "-c", "import faster_whisper, numpy").start();
            return process.waitFor() == 0;
        } catch (Exception ex) {
            return false;
        }
    }
}
