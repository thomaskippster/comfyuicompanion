package de.tki.comfyuicompanion.service.companion;

import java.util.List;

/**
 * Turns a setup snapshot into German hints. Ranking lives in {@link CompanionRecommendationEngine}.
 */
public final class AnimeCompanionAdvisor {

    private final CompanionRecommendationEngine engine = new CompanionRecommendationEngine();

    public List<CompanionHint> evaluate(CompanionSnapshot snapshot, CompanionSnoozeStore snooze, long nowEpochMs) {
        return rank(SetupSnapshot.from(snapshot), null, snooze, nowEpochMs).stream().map(RankedHint::hint).toList();
    }

    public List<RankedHint> rank(SetupSnapshot snapshot, CompanionLearning learning, CompanionSnoozeStore snooze, long nowEpochMs) {
        return engine.rank(snapshot, learning, snooze, nowEpochMs);
    }

    public List<RankedHint> phraseTop(List<RankedHint> ranked, CompanionLanguageModel model, boolean allowModel) {
        return engine.phraseTop(ranked, model, allowModel);
    }
}
