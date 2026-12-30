package de.tki.comfyuicompanion.service.companion;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the command that follows the wake word Pixel.
 * A null result means the phrase did not address Pixel.
 */
public final class PixelWake {

    private static final Pattern WAKE = Pattern.compile("(?i)\\bpixel\\b");

    private PixelWake() {
    }

    /**
     * Returns the words after Pixel, or null when Pixel was not said.
     * An empty string means the user only said the wake word.
     *
     * @param heard raw speech transcript
     * @return the command, empty if only the name was heard, or null
     */
    public static String commandAfter(String heard) {
        if (heard == null || heard.isBlank()) {
            return null;
        }
        Matcher matcher = WAKE.matcher(heard);
        if (!matcher.find()) {
            return null;
        }
        String rest = heard.substring(matcher.end()).replaceFirst("^[,\\s.:;!-]+", "").trim();
        return rest.toLowerCase(Locale.ROOT).equals("pixel") ? "" : rest;
    }
}
