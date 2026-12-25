package io.github.maltenn.skyblockultimate.features.fishing;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

enum TrophyTier {
    BRONZE, SILVER, GOLD, DIAMOND;

    private final String suffix = "." + name().toLowerCase(Locale.ROOT);

    /** Of the fish and frogs there are. Every island change asks for all of them. */
    private final Map<String, String> counters = new ConcurrentHashMap<>();

    static TrophyTier parse(String text) {
        return valueOf(text.strip().toUpperCase(Locale.ROOT));
    }

    String counter(String key) {
        String known = counters.get(key);
        return known != null ? known : counters.computeIfAbsent(key, k -> k + suffix);
    }
}
