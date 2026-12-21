package de.tki.comfyuicompanion.service.pipeline.production;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A text-only concept preview. It shows role, length, and the idea split across scenes
 * before any ComfyUI job starts.
 */
public final class ConceptOutline {

    private ConceptOutline() {
    }

    public static List<String> outline(String idea, ProductionPipelinePreset preset, ReferencePacingGuide.PacingPlan pacing) {
        ProductionPipelinePreset active = preset == null ? ProductionPipelinePreset.CINEMATIC : preset;
        List<String> sentences = sentences(idea);
        List<Double> lengths = pacing == null || pacing.sceneSeconds() == null ? List.of() : pacing.sceneSeconds();
        int count = Math.max(1, lengths.size());
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String role = active.roleAt(i);
            double seconds = lengths.get(i);
            String sentence = sentenceFor(sentences, idea, role, i);
            lines.add(String.format(Locale.US, "%d. %s (%.1fs) — %s", i + 1, role, seconds, sentence));
        }
        return List.copyOf(lines);
    }

    private static String sentenceFor(List<String> sentences, String idea, String role, int index) {
        if (sentences.isEmpty()) {
            String fallback = idea == null ? "" : idea.trim();
            return fallback.isBlank() ? role : fallback;
        }
        if (sentences.size() == 1 && index > 0) {
            return role + " on the same idea: " + sentences.get(0);
        }
        return sentences.get(Math.min(index, sentences.size() - 1));
    }

    private static List<String> sentences(String idea) {
        List<String> sentences = new ArrayList<>();
        if (idea == null || idea.isBlank()) {
            return sentences;
        }
        for (String part : idea.split("[.!?]+")) {
            String trimmed = part.trim().replaceAll("\\s+", " ");
            if (trimmed.length() > 2) {
                sentences.add(trimmed);
            }
        }
        return sentences;
    }
}
