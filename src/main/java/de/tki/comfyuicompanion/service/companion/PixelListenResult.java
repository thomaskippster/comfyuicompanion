package de.tki.comfyuicompanion.service.companion;

import java.util.Locale;

/**
 * Outcome of one Pixel listen turn: the transcript, or a reason the user can read.
 */
public record PixelListenResult(String text, String error, String engine) {

    public PixelListenResult {
        text = text == null ? "" : text.trim();
        error = error == null ? "" : error.trim();
        engine = engine == null ? "" : engine.trim();
    }

    public static PixelListenResult heard(String text, String engine) {
        return new PixelListenResult(text, "", engine);
    }

    public static PixelListenResult failed(String error, String engine) {
        return new PixelListenResult("", error, engine);
    }

    public boolean ok() {
        return !text.isBlank();
    }

    /** German when the desktop language is German, otherwise English. */
    public String userMessage() {
        if (ok()) {
            return text;
        }
        boolean german = germanUi();
        if (!error.isBlank()) {
            return german
                    ? "Spracherkennung fehlgeschlagen: " + error
                    : "Speech recognition failed: " + error;
        }
        return german
                ? "Ich habe nichts verstanden. Bitte noch einmal, etwas näher am Mikrofon."
                : "I didn't catch that. Come a little closer to the microphone and try again.";
    }

    public static boolean germanUi() {
        String language = Locale.getDefault().getLanguage();
        if (language == null || language.isBlank()) {
            language = System.getProperty("user.language", "");
        }
        return "de".equalsIgnoreCase(language);
    }
}
