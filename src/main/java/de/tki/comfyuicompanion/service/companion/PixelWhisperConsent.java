package de.tki.comfyuicompanion.service.companion;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Remembers whether the user allowed Pixel to download local Whisper files.
 */
public final class PixelWhisperConsent {

    public enum Choice {
        UNKNOWN, ACCEPTED, DECLINED
    }

    private PixelWhisperConsent() {
    }

    static Path file() {
        return PixelSpeechRecognizer.sttRoot().resolve("consent");
    }

    public static Choice current() {
        try {
            if (!Files.isRegularFile(file())) {
                return Choice.UNKNOWN;
            }
            String text = Files.readString(file(), StandardCharsets.UTF_8).trim().toLowerCase();
            if ("accepted".equals(text)) {
                return Choice.ACCEPTED;
            }
            if ("declined".equals(text)) {
                return Choice.DECLINED;
            }
        } catch (Exception ignored) {
        }
        return Choice.UNKNOWN;
    }

    public static boolean accepted() {
        return current() == Choice.ACCEPTED;
    }

    public static void remember(Choice choice) {
        if (choice == null || choice == Choice.UNKNOWN) {
            return;
        }
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), choice == Choice.ACCEPTED ? "accepted" : "declined", StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }
}
