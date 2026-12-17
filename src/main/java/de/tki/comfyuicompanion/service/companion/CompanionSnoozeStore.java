package de.tki.comfyuicompanion.service.companion;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Remembers dismissed hints until a timestamp. Callers persist the map themselves.
 */
public final class CompanionSnoozeStore {
    private final Map<String, Long> untilEpochMs = new HashMap<>();

    public synchronized boolean isSnoozed(String id, long nowEpochMs) {
        if (id == null) {
            return false;
        }
        Long until = untilEpochMs.get(id);
        if (until == null) {
            return false;
        }
        if (until <= nowEpochMs) {
            untilEpochMs.remove(id);
            return false;
        }
        return true;
    }

    public synchronized void snooze(String id, long untilEpochMs) {
        if (id == null || id.isBlank()) {
            return;
        }
        this.untilEpochMs.put(id, untilEpochMs);
    }

    public synchronized Map<String, Long> snapshot() {
        return Map.copyOf(untilEpochMs);
    }

    public synchronized void replace(Map<String, Long> stored) {
        untilEpochMs.clear();
        if (stored != null) {
            untilEpochMs.putAll(stored);
        }
    }

    public synchronized void dropExpired(long nowEpochMs) {
        Iterator<Map.Entry<String, Long>> it = untilEpochMs.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue() <= nowEpochMs) {
                it.remove();
            }
        }
    }
}
