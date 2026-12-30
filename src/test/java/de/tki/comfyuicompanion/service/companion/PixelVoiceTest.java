package de.tki.comfyuicompanion.service.companion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PixelVoiceTest {

    @Test
    void emptySpeechIsANoOp() {
        PixelVoice voice = new PixelVoice();
        assertDoesNotThrow(() -> voice.speak("  "));
        voice.close();
    }

    @Test
    void kokoroDownloadIsSkippedInTheTestHarness() {
        System.setProperty("comfyuicompanion.skipPixelTtsDownload", "true");
        assertTrue(PixelVoice.testsSkipHeavySetup());
        PixelVoice voice = new PixelVoice();
        assertFalse(voice.tryKokoro("hello"));
        voice.close();
    }

    @Test
    void ttsCacheLivesInTheCompanionHome() {
        assertTrue(PixelVoice.ttsRoot().toString().replace('\\', '/').contains(".comfyui-companion/tts/kokoro"));
    }

    @Test
    void powershellUtf16IsReadable() {
        byte[] utf16 = "Galerie".getBytes(java.nio.charset.StandardCharsets.UTF_16LE);
        assertTrue(PixelVoice.decodeOutput(utf16).equals("Galerie"));
        assertTrue(PixelVoice.decodeOutput("hello".getBytes(java.nio.charset.StandardCharsets.UTF_8)).equals("hello"));
    }

    @Test
    void germanRepliesUseAGermanWindowsVoice() throws Exception {
        String script = String.join("\n", PixelVoice.windowsSpeak("Hallo, öffne die Galerie"));
        assertTrue(script.contains("de-DE"));
        assertFalse(script.contains("en-US"));
        String english = String.join("\n", PixelVoice.windowsSpeak("Open the gallery"));
        assertTrue(english.contains("en-US"));
        assertFalse(PixelVoice.looksLikeRecognizerError("Pixel, öffne die Galerie"));
        assertTrue(PixelVoice.looksLikeRecognizerError("Exception calling SetInputToDefaultAudioDevice"));
        String listen = String.join("\n", PixelVoice.windowsListen(8));
        assertTrue(listen.contains("de-DE"));
        assertTrue(listen.contains("SetInputToDefaultAudioDevice"));
        String fileListen = String.join("\n", PixelVoice.windowsListenFile(java.nio.file.Path.of("clip.wav")));
        assertTrue(fileListen.contains("SetInputToWaveFile"));
        assertFalse(fileListen.contains("SetInputToDefaultAudioDevice"));
    }

    @Test
    void failedListenIsVisible() {
        PixelListenResult empty = PixelListenResult.failed("", "whisper");
        assertFalse(empty.ok());
        String message = empty.userMessage().toLowerCase();
        assertTrue(message.contains("microphone") || message.contains("mikrofon")
                || message.contains("verstanden") || message.contains("catch"));
        PixelListenResult broken = PixelListenResult.failed("Python 3 fehlt", "whisper");
        assertTrue(broken.userMessage().contains("Python 3 fehlt"));
        PixelListenResult heard = PixelListenResult.heard(
                "Erzeuge das Bild von einem Baum mit grünen Äpfeln.", "whisper");
        assertTrue(heard.ok());
        assertEquals(heard.text(), heard.userMessage());
    }
}
