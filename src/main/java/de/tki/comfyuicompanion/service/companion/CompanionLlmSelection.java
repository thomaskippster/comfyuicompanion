package de.tki.comfyuicompanion.service.companion;

import java.util.Locale;
import java.util.function.Predicate;

/**
 * Picks Qwen when that preset is configured and the file is present, otherwise Gemma, otherwise rules.
 */
public final class CompanionLlmSelection {

    public record Choice(CompanionLlmBackend backend, String presetId) {
    }

    private CompanionLlmSelection() {
    }

    public static Choice choose(String activePresetId, Predicate<String> downloaded) {
        Predicate<String> present = downloaded == null ? id -> false : downloaded;
        String id = activePresetId == null ? "" : activePresetId.trim().toLowerCase(Locale.ROOT);
        boolean qwenConfigured = id.contains("qwen");
        if (qwenConfigured && present.test(id)) {
            return new Choice(CompanionLlmBackend.QWEN, id);
        }
        if (present.test("gemma-3-4b")) {
            return new Choice(CompanionLlmBackend.GEMMA, "gemma-3-4b");
        }
        if (id.contains("gemma") && present.test(id)) {
            return new Choice(CompanionLlmBackend.GEMMA, id);
        }
        if (present.test("qwen-2.5-7b")) {
            return new Choice(CompanionLlmBackend.QWEN, "qwen-2.5-7b");
        }
        if (present.test("qwen-2.5-1.5b")) {
            return new Choice(CompanionLlmBackend.QWEN, "qwen-2.5-1.5b");
        }
        return new Choice(CompanionLlmBackend.RULES, null);
    }
}
