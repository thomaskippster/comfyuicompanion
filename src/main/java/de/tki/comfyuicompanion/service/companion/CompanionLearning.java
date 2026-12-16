package de.tki.comfyuicompanion.service.companion;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Local memory of what the user dismissed or already accepted. No prompts and no secrets.
 */
public final class CompanionLearning {

    private final Map<String, Integer> dismissed = new HashMap<>();
    private final Set<String> accepted = new HashSet<>();

    public int adjust(String id, int score) {
        int times = dismissed.getOrDefault(id, 0);
        if (times <= 0) {
            return score;
        }
        return Math.max(1, score / (1 + times));
    }

    public boolean isAccepted(String id) {
        return accepted.contains(id);
    }

    public void accept(String id) {
        if (id != null && !id.isBlank()) {
            accepted.add(id);
        }
    }

    public void dismiss(String id) {
        if (id != null && !id.isBlank()) {
            dismissed.merge(id, 1, Integer::sum);
        }
    }

    public void forgetSolved(Set<String> stillMatching) {
        accepted.removeIf(id -> stillMatching == null || !stillMatching.contains(id));
    }

    public Map<String, Integer> dismissedCounts() {
        return Map.copyOf(dismissed);
    }

    public Set<String> acceptedIds() {
        return Set.copyOf(accepted);
    }

    public void load(Map<String, Integer> dismissedCounts, Set<String> acceptedIds) {
        dismissed.clear();
        accepted.clear();
        if (dismissedCounts != null) {
            dismissed.putAll(dismissedCounts);
        }
        if (acceptedIds != null) {
            accepted.addAll(acceptedIds);
        }
    }
}
