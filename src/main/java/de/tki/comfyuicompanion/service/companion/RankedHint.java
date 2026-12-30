package de.tki.comfyuicompanion.service.companion;

/**
 * One ranked German suggestion. The score already includes dismissal down-ranking.
 */
public record RankedHint(CompanionHint hint, int score, String category) {
}
