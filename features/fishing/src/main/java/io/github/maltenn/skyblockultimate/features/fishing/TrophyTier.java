package io.github.maltenn.skyblockultimate.features.fishing;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

enum TrophyTier {
    BRONZE, SILVER, GOLD, DIAMOND;

    private final String suffix = "." + name().toLowerCase(Locale.ROOT);

    private final String sinceSuffix = suffix + "_since";

    private final String freshSuffix = suffix + "_fresh";

    /** Of the fish and frogs there are. Every island change asks for all of them. */
    private final Map<String, String> counters = new ConcurrentHashMap<>();

    static TrophyTier parse(String text) {
        return valueOf(text.strip().toUpperCase(Locale.ROOT));
    }

    /** The counter of catches since the last one of this tier. */
    String since(String key) {
        return key + sinceSuffix;
    }

    /** 1 when one of this tier may have been caught after Odger was last read, else 0. */
    String fresh(String key) {
        return key + freshSuffix;
    }

    String counter(String key) {
        String known = counters.get(key);
        return known != null ? known : counters.computeIfAbsent(key, k -> k + suffix);
    }
}
