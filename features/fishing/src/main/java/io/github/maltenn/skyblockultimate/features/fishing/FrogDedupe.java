package io.github.maltenn.skyblockultimate.features.fishing;

import java.util.HashMap;
import java.util.Map;

/** Consume a discovery credit once, so two real catches in quick succession still count. */
final class FrogDedupe {
    private final Map<String, Long> catches = new HashMap<>();
    private final Map<String, Long> discoveries = new HashMap<>();

    private static boolean recent(Long before, long now) {
        return before != null && now >= before && now - before <= 3000;
    }

    boolean alreadyCounted(String cell, long now) {
        return recent(discoveries.get(cell), now);
    }

    // An inventory snapshot may reach the reader before either chat event.
    void itemFound(String key, TrophyTier tier, long now) {
        discoveries.put(tier.counter(key), now);
    }

    boolean catchLine(String key, TrophyTier tier, long now) {
        String cell = tier.counter(key);
        catches.put(cell, now);
        return !recent(discoveries.remove(cell), now);
    }

    boolean discovery(String key, TrophyTier tier, long now) {
        String cell = tier.counter(key);
        if (recent(catches.get(cell), now) || alreadyCounted(cell, now)) return false;
        discoveries.put(cell, now);
        return true;
    }
}
