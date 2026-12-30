package de.tki.comfyuicompanion.service.companion;

import de.tki.comfyuicompanion.util.ConsoleAnsiSanitizer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns pip and Hugging Face progress output into console lines a person can follow.
 */
final class PixelProgressLines {

    private static final Pattern PERCENT = Pattern.compile("(\\d{1,3})\\s*%");

    private int lastPercent = -1;

    PixelProgressLines() {
    }

    void reset() {
        lastPercent = -1;
    }

    String accept(String raw) {
        if (raw == null) {
            return null;
        }
        String line = ConsoleAnsiSanitizer.stripAnsiCodes(raw).replace('\u0008', ' ').trim();
        if (line.isEmpty()) {
            return null;
        }
        Matcher matcher = PERCENT.matcher(line);
        if (matcher.find()) {
            int percent = Integer.parseInt(matcher.group(1));
            if (percent < 0 || percent > 100) {
                return line;
            }
            if (lastPercent >= 0 && percent < 100 && percent - lastPercent < 5) {
                return null;
            }
            lastPercent = percent;
        }
        return line;
    }

    static void read(InputStream in, Consumer<String> onLine) throws IOException {
        PixelProgressLines filter = new PixelProgressLines();
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int next;
        while ((next = in.read()) != -1) {
            if (next == '\n' || next == '\r') {
                flush(buffer, filter, onLine);
            } else {
                buffer.write(next);
            }
        }
        flush(buffer, filter, onLine);
    }

    private static void flush(ByteArrayOutputStream buffer, PixelProgressLines filter, Consumer<String> onLine) {
        if (buffer.size() == 0) {
            return;
        }
        String line = buffer.toString(StandardCharsets.UTF_8);
        buffer.reset();
        String visible = filter.accept(line);
        if (visible != null && onLine != null) {
            onLine.accept(visible);
        }
    }
}
