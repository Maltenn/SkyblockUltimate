package io.github.maltenn.skyblockultimate.platform.net;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What players wear, and whom to ask about next. Client thread only. Answers outlive a change of island: that
 * is a new connection on Hypixel, and the same party would be asked about again on every warp.
 */
final class CosmeticsCache {
    /** The backend's limit for one lookup. */
    static final int BATCH = 100;
    static final Duration DEBOUNCE = Duration.ofSeconds(2);
    static final Duration WEARS = Duration.ofMinutes(5);
    static final Duration WEARS_NOTHING = Duration.ofMinutes(10);
    private static final int MOST = 2000;

    private record Entry(Map<String, String> worn, Instant until) {
    }

    private final Map<UUID, Entry> known = new HashMap<>();
    private Instant firstUnknown;

    /** The last answer; one that ran out stays until the next, so nothing blinks. */
    Map<String, String> equipped(UUID player) {
        Entry entry = known.get(player);
        return entry == null ? Map.of() : entry.worn;
    }

    /** Whom to ask about now: empty until new players have been in view for a moment, then up to 100. */
    List<UUID> due(Collection<UUID> inView, Instant now) {
        var unknown = new ArrayList<UUID>();
        for (UUID player : inView) {
            Entry entry = known.get(player);
            if ((entry == null || !now.isBefore(entry.until)) && unknown.size() < BATCH) {
                unknown.add(player);
            }
        }
        if (unknown.isEmpty()) {
            firstUnknown = null;
            return List.of();
        }
        if (firstUnknown == null) {
            firstUnknown = now;
        }
        return now.isBefore(firstUnknown.plus(DEBOUNCE)) ? List.of() : unknown;
    }

    void answer(List<UUID> asked, Map<UUID, Map<String, String>> worn, Instant now) {
        firstUnknown = null;
        if (known.size() + asked.size() > MOST) {
            known.values().removeIf(entry -> !now.isBefore(entry.until));
            if (known.size() + asked.size() > MOST) {
                known.clear();
            }
        }
        for (UUID player : asked) {
            var wears = worn.getOrDefault(player, Map.of());
            known.put(player, new Entry(wears, now.plus(wears.isEmpty() ? WEARS_NOTHING : WEARS)));
        }
    }

    void clear() {
        known.clear();
        firstUnknown = null;
    }
}
