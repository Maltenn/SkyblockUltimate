package io.github.maltenn.skyblockultimate.features.fishing;

import java.util.Locale;

enum TrophyTier {
    BRONZE, SILVER, GOLD, DIAMOND;

    private final String suffix = "." + name().toLowerCase(Locale.ROOT);

    static TrophyTier parse(String text) {
        return valueOf(text.strip().toUpperCase(Locale.ROOT));
    }

    private final String suffix = "." + name().toLowerCase(Locale.ROOT);

    String counter(String key) {
        return key + suffix;
    }
}
