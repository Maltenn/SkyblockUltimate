package io.github.maltenn.skyblockultimate.features.items;

import java.util.HashMap;
import java.util.Map;

/** One continuous opening. No inventory or elapsed-time inference. */
final class InfernoLedger {
    record Change(long added, Map<String, Long> loot) {}
    private final Map<String, Long> peaks = new HashMap<>();
    private Map<String, Long> previous;
    private int tier;

    void close() {
        peaks.clear();
        previous = null;
    }

    Change read(int nextTier, String fuel, long count, Map<String, Long> stored) {
        if (tier != nextTier) close();
        tier = nextTier;
        long added = 0;
        if (fuel != null) {
            long peak = peaks.getOrDefault(fuel, 0L);
            if (previous != null) added = Math.max(0, count - peak);
            if (count > peak) peaks.put(fuel, count);
        }
        var loot = new HashMap<String, Long>();
        if (previous != null) previous.forEach((key, amount) -> {
            long taken = amount - stored.getOrDefault(key, 0L);
            if (taken > 0) loot.put(key, taken);
        });
        previous = Map.copyOf(stored);
        return new Change(added, loot);
    }
}
