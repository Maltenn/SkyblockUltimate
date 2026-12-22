package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.HashMap;
import java.util.Map;

/** Personal totals survive a move between the dungeon and hub, recent echoes do not. */
final class RewardBook {
    private final Map<String, Integer> counts = new HashMap<>();
    private final Map<String, Long> recent = new HashMap<>();
    private long total;
    private long coins;
    private String last = "";

    void clearRecent() {
        recent.clear();
    }

    boolean accept(String item, boolean own, long value, long now) {
        Long previous = recent.get(item);
        if (previous != null && now - previous < (own ? 2000 : 3000)) return false;
        if (own) {
            recent.put(item, now);
            counts.merge(item, 1, Integer::sum);
            total++;
            coins += value;
            last = item;
        }
        return true;
    }

    int count(String item) {
        return counts.getOrDefault(item, 0);
    }

    long total() {
        return total;
    }

    long coins() {
        return coins;
    }

    String last() {
        return last;
    }
}
