package io.github.maltenn.skyblockultimate.features.fishing;

import java.util.Locale;

enum TrophyTier {
    BRONZE, SILVER, GOLD, DIAMOND;

    static TrophyTier parse(String text) {
        return valueOf(text.strip().toUpperCase(Locale.ROOT));
    }

    String counter(String key) {
        return key + "." + name().toLowerCase(Locale.ROOT);
    }
}
