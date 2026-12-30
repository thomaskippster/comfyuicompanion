package de.tki.comfyuicompanion.service.companion;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Ranks the rule catalog. Dismissal lowers a score, an accepted suggestion stays hidden
 * while its condition is still true. Optional local wording never changes the order.
 */
public final class CompanionRecommendationEngine {

    public List<RankedHint> rank(SetupSnapshot snapshot, CompanionLearning learning, CompanionSnoozeStore snooze, long nowEpochMs) {
        if (snapshot == null) {
            return List.of();
        }
        List<CompanionRuleCatalog.Rule> matched = new ArrayList<>();
        for (CompanionRuleCatalog.Rule rule : CompanionRuleCatalog.rules()) {
            if (rule.matches().test(snapshot)) {
                matched.add(rule);
            }
        }
        Set<String> matchingIds = new HashSet<>();
        for (CompanionRuleCatalog.Rule rule : matched) {
            matchingIds.add(rule.id());
        }
        if (learning != null) {
            learning.forgetSolved(matchingIds);
        }
        List<RankedHint> ranked = new ArrayList<>();
        for (CompanionRuleCatalog.Rule rule : matched) {
            if (snooze != null && snooze.isSnoozed(rule.id(), nowEpochMs)) {
                continue;
            }
            if (learning != null && learning.isAccepted(rule.id())) {
                continue;
            }
            int score = learning == null ? rule.score() : learning.adjust(rule.id(), rule.score());
            ranked.add(new RankedHint(toHint(rule, snapshot), score, rule.category()));
        }
        ranked.sort(Comparator.comparingInt(RankedHint::score).reversed().thenComparing(item -> item.hint().id()));
        return List.copyOf(ranked);
    }

    public List<RankedHint> phraseTop(List<RankedHint> ranked, CompanionLanguageModel model, boolean allowModel) {
        if (ranked == null || ranked.isEmpty() || !allowModel || model == null || model.backend() == CompanionLlmBackend.RULES) {
            return ranked == null ? List.of() : ranked;
        }
        RankedHint top = ranked.get(0);
        if ("Modelle".equals(top.category())) {
            return ranked;
        }
        try {
            Optional<String> reply = model.complete(CompanionPromptSanitizer.SYSTEM_PROMPT, userPrompt(ranked));
            String cleaned = CompanionPromptSanitizer.cleanReply(reply.orElse(""));
            if (cleaned.isEmpty()) {
                return ranked;
            }
            CompanionHint rewritten = new CompanionHint(
                    top.hint().id(),
                    top.hint().mood(),
                    top.hint().title(),
                    cleaned,
                    top.hint().actionLabel(),
                    top.hint().action(),
                    true);
            List<RankedHint> copy = new ArrayList<>(ranked);
            copy.set(0, new RankedHint(rewritten, top.score(), top.category()));
            return List.copyOf(copy);
        } catch (RuntimeException ex) {
            return ranked;
        }
    }

    static String userPrompt(List<RankedHint> ranked) {
        StringBuilder text = new StringBuilder();
        text.append("Rewrite the first suggestion as one short English sentence. Do not mention downloads or weight files.\n");
        int limit = Math.min(3, ranked.size());
        for (int i = 0; i < limit; i++) {
            RankedHint item = ranked.get(i);
            text.append(i + 1).append(". ").append(item.category()).append(": ").append(item.hint().title()).append('\n');
        }
        String prompt = text.toString();
        if (CompanionPromptSanitizer.containsSecret(prompt)) {
            return "Write one short English hint. Do not mention secrets or downloads.";
        }
        return prompt;
    }

    private static CompanionHint toHint(CompanionRuleCatalog.Rule rule, SetupSnapshot snapshot) {
        CompanionRuleCatalog.HintText text = rule.text();
        String message = text.message();
        if ("video-models-missing".equals(rule.id()) && !snapshot.missingVideoModels.isEmpty()) {
            message = "Für den Video Architect fehlen noch: " + String.join(", ", snapshot.missingVideoModels) + ".";
        } else if ("video-nodes-missing".equals(rule.id()) && !snapshot.missingCustomNodes.isEmpty()) {
            message = "Dem Video Architect fehlen noch: " + String.join(", ", snapshot.missingCustomNodes) + ".";
        } else if ("api-keys-missing".equals(rule.id()) && !snapshot.missingApiKeyProviders.isEmpty()) {
            message = "Für " + String.join(" und ", snapshot.missingApiKeyProviders) + " ist noch kein Schlüssel hinterlegt.";
        } else if ("comfy-unreachable".equals(rule.id()) && snapshot.comfyEndpoint != null && !snapshot.comfyEndpoint.isBlank()) {
            message = "ComfyUI wurde gestartet, aber " + snapshot.comfyEndpoint + " antwortet nicht. Die Konsole oder ein kurzer Scan zeigt, woran es liegt.";
        }
        return new CompanionHint(rule.id(), text.mood(), text.title(), message, text.actionLabel(), text.action(), false);
    }
}
